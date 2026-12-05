package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.person.Person;

/**
 * Testy jednostkowe reguł umowy i obliczania należności, bez Springa i bazy.
 */
class TravelContractTest {

    private static final TravelPeriod JULY = new TravelPeriod(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));

    private TravelAgency agency;
    private Person anna;
    private Person jan;
    private Person piotr;
    private PriceListEntry fitnessPrice;
    private PriceListEntry tripPrice;

    @BeforeEach
    void setUp() {
        agency = new TravelAgency("Słoneczne Podróże");
        anna = new Person("Anna", "Kowalska");
        jan = new Person("Jan", "Kowalski");
        piotr = new Person("Piotr", "Nowak");
        fitnessPrice = new PriceListEntry(new TravelService("Fitness"), new BigDecimal("50"));
        tripPrice = new PriceListEntry(new TravelService("Wycieczka do Gdańska"), new BigDecimal("150"));
    }

    private TravelContract cruiseFor(Person client, String basePrice) {
        return new TravelContract("M1/001", agency, client, HolidayType.CRUISE, JULY, "Gdynia",
                new BigDecimal(basePrice));
    }

    @Nested
    class Participants {

        @Test
        void soloTripHasOnlyTheClient() {
            TravelContract contract = cruiseFor(anna, "2400");

            assertThat(contract.isSolo()).isTrue();
            assertThat(contract.getCompanions()).isEmpty();
            assertThat(contract.participants()).containsExactly(anna);
        }

        @Test
        void groupTripListsClientFirstThenCompanions() {
            TravelContract contract = cruiseFor(anna, "2400");

            contract.addCompanion(jan);
            contract.addCompanion(piotr);

            assertThat(contract.isSolo()).isFalse();
            assertThat(contract.getCompanions()).containsExactly(jan, piotr);
            assertThat(contract.participants()).containsExactly(anna, jan, piotr);
        }

        @Test
        void clientCannotBeAlsoCompanion() {
            TravelContract contract = cruiseFor(anna, "2400");

            assertThatThrownBy(() -> contract.addCompanion(anna))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("podpisuje tę umowę");
            assertThat(contract.isSolo()).isTrue();
        }

        @Test
        void companionCannotBeAddedTwice() {
            TravelContract contract = cruiseFor(anna, "2400");
            contract.addCompanion(jan);

            assertThatThrownBy(() -> contract.addCompanion(jan))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("jest już osobą towarzyszącą");
            assertThat(contract.getCompanions()).containsExactly(jan);
        }

        @Test
        void namesakesAreDifferentPeople() {
            TravelContract contract = cruiseFor(anna, "2400");

            contract.addCompanion(new Person("Anna", "Kowalska"));

            assertThat(contract.participants()).hasSize(2);
        }

        @Test
        void companionCannotBecomeClientWithoutBeingRemovedFirst() {
            TravelContract contract = cruiseFor(anna, "2400");
            contract.addCompanion(jan);

            assertThatThrownBy(() -> contract.changeClient(jan))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(contract.getClient()).isSameAs(anna);

            contract.removeCompanion(jan);
            contract.changeClient(jan);
            assertThat(contract.participants()).containsExactly(jan);
        }

        @Test
        void replaceCompanionsIsAllOrNothing() {
            TravelContract contract = cruiseFor(anna, "2400");
            contract.addCompanion(jan);

            // Lista z klientem jest błędna: poprzedni skład musi zostać.
            assertThatThrownBy(() -> contract.replaceCompanions(List.of(piotr, anna)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(contract.getCompanions()).containsExactly(jan);

            contract.replaceCompanions(List.of(piotr));
            assertThat(contract.getCompanions()).containsExactly(piotr);

            contract.replaceCompanions(List.of());
            assertThat(contract.isSolo()).isTrue();
        }

        @Test
        void samePersonCanSignOneContractAndAccompanyOnAnother() {
            TravelContract annaSigns = cruiseFor(anna, "2400");
            annaSigns.addCompanion(jan);

            TravelContract piotrSigns = new TravelContract("M1/002", agency, piotr,
                    HolidayType.ALL_INCLUSIVE, JULY, "Hurghada", new BigDecimal("3000"));
            piotrSigns.addCompanion(anna);

            assertThat(annaSigns.getClient()).isSameAs(anna);
            assertThat(piotrSigns.getCompanions()).containsExactly(anna);
        }
    }

    @Nested
    class Amounts {

        @Test
        void contractWithoutItemsCostsBasePrice() {
            TravelContract contract = cruiseFor(anna, "2400");

            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
        }

        @Test
        void exampleFromSpecificationCosts2500() {
            // Baza 2400 zł + wycieczka w cenie + dwa wejścia na fitness po 50 zł = 2500,00 zł.
            TravelContract contract = cruiseFor(anna, "2400");
            contract.addCompanion(jan);
            contract.addItem(tripPrice, 1, ItemCharge.INCLUDED);
            contract.addItem(fitnessPrice, 2, ItemCharge.EXTRA);

            assertThat(contract.extrasAmount()).isEqualTo(new BigDecimal("100.00"));
            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        }

        @Test
        void includedServiceIsVisibleButAddsZero() {
            TravelContract contract = cruiseFor(anna, "2400");

            ContractItem trip = contract.addItem(tripPrice, 1, ItemCharge.INCLUDED);

            assertThat(contract.getItems()).containsExactly(trip);
            assertThat(trip.isIncludedInPrice()).isTrue();
            assertThat(trip.getAgreedUnitPrice()).isEqualTo(new BigDecimal("150.00"));
            assertThat(trip.subtotal()).isEqualTo(new BigDecimal("0.00"));
            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
        }

        @Test
        void catalogPriceRiseDoesNotChangeConcludedContract() {
            TravelContract contract = cruiseFor(anna, "2400");
            ContractItem fitness = contract.addItem(fitnessPrice, 2, ItemCharge.EXTRA);

            fitnessPrice.changePrice(new BigDecimal("80"));

            assertThat(fitness.getAgreedUnitPrice()).isEqualTo(new BigDecimal("50.00"));
            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        }

        @Test
        void newItemTakesPriceValidAtTheMomentOfChoice() {
            fitnessPrice.changePrice(new BigDecimal("80"));
            TravelContract contract = cruiseFor(anna, "2400");

            contract.addItem(fitnessPrice, 2, ItemCharge.EXTRA);

            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2560.00"));
        }

        @Test
        void itemKeepsServiceNameFromMomentOfChoice() {
            TravelContract contract = cruiseFor(anna, "2400");
            ContractItem fitness = contract.addItem(fitnessPrice, 1, ItemCharge.EXTRA);

            fitnessPrice.getService().rename("Siłownia");

            assertThat(fitness.getServiceName()).isEqualTo("Fitness");
        }

        @Test
        void changingDatesOrParticipantsKeepsItemPrices() {
            TravelContract contract = cruiseFor(anna, "2400");
            contract.addItem(fitnessPrice, 2, ItemCharge.EXTRA);
            fitnessPrice.changePrice(new BigDecimal("80"));

            contract.reschedule(new TravelPeriod(LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8)));
            contract.addCompanion(jan);
            contract.changeClient(piotr);

            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        }

        @Test
        void quantityChangeAndRemovalRecalculateTotal() {
            TravelContract contract = cruiseFor(anna, "2400");
            ContractItem fitness = contract.addItem(fitnessPrice, 2, ItemCharge.EXTRA);

            contract.changeItemQuantity(fitness, 3);
            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2550.00"));

            contract.removeItem(fitness);
            assertThat(contract.getItems()).isEmpty();
            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
        }

        @Test
        void quantityMustBePositive() {
            TravelContract contract = cruiseFor(anna, "2400");

            assertThatThrownBy(() -> contract.addItem(fitnessPrice, 0, ItemCharge.EXTRA))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Ilość");
            assertThat(contract.getItems()).isEmpty();

            ContractItem fitness = contract.addItem(fitnessPrice, 2, ItemCharge.EXTRA);
            assertThatThrownBy(() -> contract.changeItemQuantity(fitness, -1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(fitness.getQuantity()).isEqualTo(2);
        }

        @Test
        void sameServiceWithSameChargeCannotBeAddedTwice() {
            TravelContract contract = cruiseFor(anna, "2400");
            contract.addItem(fitnessPrice, 1, ItemCharge.EXTRA);

            assertThatThrownBy(() -> contract.addItem(fitnessPrice, 1, ItemCharge.EXTRA))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("zmień jej ilość");

            // Ta sama usługa raz w cenie i raz dodatkowo płatna jest dozwolona.
            contract.addItem(fitnessPrice, 1, ItemCharge.INCLUDED);
            assertThat(contract.getItems()).hasSize(2);
        }

        @Test
        void restoredItemKeepsHistoricalNameAndPriceAndFollowsTheSameRules() {
            TravelContract contract = cruiseFor(anna, "2400");
            TravelService fitness = fitnessPrice.getService();

            ContractItem restored = contract.restoreItem(fitness, "Siłownia", new BigDecimal("50"), 2, ItemCharge.EXTRA);

            assertThat(restored.getServiceName()).isEqualTo("Siłownia");
            assertThat(restored.getAgreedUnitPrice()).isEqualTo(new BigDecimal("50.00"));
            assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
            assertThatThrownBy(() -> contract.restoreItem(fitness, "Fitness", BigDecimal.TEN, 1, ItemCharge.EXTRA))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("zmień jej ilość");
            assertThatThrownBy(() -> contract.restoreItem(fitness, " ", BigDecimal.TEN, 1, ItemCharge.INCLUDED))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Nazwa usługi");
            assertThatThrownBy(() -> contract.restoreItem(fitness, "Fitness", new BigDecimal("-1"), 1,
                    ItemCharge.INCLUDED)).isInstanceOf(IllegalArgumentException.class);
            assertThat(contract.getItems()).containsExactly(restored);
        }

        @Test
        void itemFromAnotherContractIsRejected() {
            TravelContract first = cruiseFor(anna, "2400");
            TravelContract second = cruiseFor(jan, "2400");
            ContractItem foreign = second.addItem(fitnessPrice, 1, ItemCharge.EXTRA);

            assertThatThrownBy(() -> first.removeItem(foreign))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> first.changeItemQuantity(foreign, 5))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RequiredData {

        @Test
        void numberAndPlaceAreStrippedAndRequired() {
            TravelContract contract = new TravelContract("  M1/001 ", agency, anna, HolidayType.CRUISE, JULY,
                    "  Gdynia ", new BigDecimal("2400"));

            assertThat(contract.getNumber()).isEqualTo("M1/001");
            assertThat(contract.getPlace()).isEqualTo("Gdynia");
            assertThatThrownBy(() -> contract.changeNumber(" "))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Numer umowy");
            assertThatThrownBy(() -> contract.changePlace(""))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Miejsce");
        }

        @Test
        void agencyClientTypeAndPeriodAreRequired() {
            BigDecimal base = new BigDecimal("2400");

            assertThatThrownBy(() -> new TravelContract("M1/001", null, anna, HolidayType.CRUISE, JULY, "Gdynia", base))
                    .hasMessageContaining("Biuro podróży");
            assertThatThrownBy(() -> new TravelContract("M1/001", agency, null, HolidayType.CRUISE, JULY, "Gdynia", base))
                    .hasMessageContaining("Klient");
            assertThatThrownBy(() -> new TravelContract("M1/001", agency, anna, null, JULY, "Gdynia", base))
                    .hasMessageContaining("Typ wypoczynku");
            assertThatThrownBy(() -> new TravelContract("M1/001", agency, anna, HolidayType.CRUISE, null, "Gdynia", base))
                    .hasMessageContaining("Termin");
        }

        @Test
        void basePriceMustBeNonNegative() {
            assertThatThrownBy(() -> cruiseFor(anna, "-1"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cena bazowa");
            assertThat(cruiseFor(anna, "0").totalAmount()).isEqualTo(new BigDecimal("0.00"));
        }

        @Test
        void holidayTypeIsStoredOnContract() {
            TravelContract contract = cruiseFor(anna, "2400");

            assertThat(contract.getHolidayType()).isEqualTo(HolidayType.CRUISE);
            assertThat(contract.getHolidayType().placeLabel()).isEqualTo("Port rozpoczęcia rejsu");

            contract.changeHolidayType(HolidayType.DYNAMIC_PACKAGE);
            assertThat(contract.getHolidayType()).isEqualTo(HolidayType.DYNAMIC_PACKAGE);
        }
    }
}

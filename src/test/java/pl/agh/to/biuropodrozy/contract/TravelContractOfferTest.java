package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/** Reguły oferty stosowane do umowy (bez Springa i bazy). */
class TravelContractOfferTest {

    /** 8 dni. */
    private static final TravelPeriod JULY = new TravelPeriod(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));

    private TravelAgency agency;
    private Person anna;
    private Person jan;
    private ServiceProvider spa;
    private ServiceProvider restaurant;
    private ServiceProvider localTours;
    private ServiceProvider carRental;
    private PriceListEntry fitness;
    private PriceListEntry massage;
    private PriceListEntry snacks;
    private PriceListEntry excursion;
    private PriceListEntry carHire;
    private PriceListEntry legacyService;

    @BeforeEach
    void setUp() {
        agency = new TravelAgency("Słoneczne Podróże");
        anna = new Person("Anna", "Kowalska");
        jan = new Person("Jan", "Kowalski");
        spa = new ServiceProvider("SPA Relax", ProviderType.SPA);
        restaurant = new ServiceProvider("Bistro", ProviderType.RESTAURANT);
        localTours = new ServiceProvider("Gdańsk Tour", ProviderType.LOCAL_TOURS);
        carRental = new ServiceProvider("Rent Car", ProviderType.CAR_RENTAL);
        fitness = price("Fitness", ServiceCategory.FITNESS, spa, "50");
        massage = price("Masaż", ServiceCategory.MASSAGE, spa, "120");
        snacks = price("Przekąska", ServiceCategory.SNACKS, restaurant, "15");
        excursion = price("Wycieczka do Gdańska", ServiceCategory.EXCURSIONS, localTours, "150");
        carHire = price("Wynajem auta", ServiceCategory.CAR_RENTAL, carRental, "300");
        legacyService = new PriceListEntry(new TravelService("Usługa bez kategorii"), new BigDecimal("10"));
    }

    private static PriceListEntry price(String name, ServiceCategory category, ServiceProvider provider, String amount) {
        return new PriceListEntry(new TravelService(name, category, provider), new BigDecimal(amount));
    }

    private TravelContract contract(HolidayType type) {
        return new TravelContract("M2/001", agency, anna, type, JULY, "Gdynia", new BigDecimal("2400"));
    }

    @Test
    void includedServiceCannotBeChargedExtra() {
        TravelContract contract = contract(HolidayType.ALL_INCLUSIVE);

        assertThatThrownBy(() -> contract.addItem(fitness, 1, ItemCharge.EXTRA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Fitness")
                .hasMessageContaining("zawsze w cenie");
        assertThat(contract.getItems()).isEmpty();
        assertThatCode(() -> contract.addItem(fitness, 1, ItemCharge.INCLUDED)).doesNotThrowAnyException();
    }

    @Test
    void paidServiceCannotBeIncludedInPrice() {
        TravelContract contract = contract(HolidayType.CRUISE);

        assertThatThrownBy(() -> contract.addItem(fitness, 1, ItemCharge.INCLUDED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nie może być wliczona w cenę")
                .hasMessageContaining("Płatne");
        contract.addItem(fitness, 2, ItemCharge.EXTRA);
        assertThat(contract.extrasAmount()).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void serviceUnavailableInHolidayTypeIsRejected() {
        TravelContract contract = contract(HolidayType.ALL_INCLUSIVE);

        assertThatThrownBy(() -> contract.addItem(carHire, 1, ItemCharge.EXTRA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Wynajem auta")
                .hasMessageContaining("nie jest dostępna")
                .hasMessageContaining("All Inclusive");
    }

    @Test
    void dynamicPackageRejectsServicesItDoesNotOffer() {
        TravelContract contract = contract(HolidayType.DYNAMIC_PACKAGE);

        assertThatThrownBy(() -> contract.addItem(massage, 1, ItemCharge.EXTRA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nie jest dostępna");
        contract.addItem(carHire, 1, ItemCharge.EXTRA);
        contract.addItem(excursion, 2, ItemCharge.EXTRA);
        assertThat(contract.extrasAmount()).isEqualTo(new BigDecimal("600.00"));
    }

    @Test
    void servicesWithoutCategoryAreNotRestricted() {
        TravelContract contract = contract(HolidayType.DYNAMIC_PACKAGE);

        contract.addItem(legacyService, 1, ItemCharge.INCLUDED);
        contract.addItem(legacyService, 1, ItemCharge.EXTRA);

        assertThatCode(contract::checkOffer).doesNotThrowAnyException();
    }

    @Test
    void dynamicPackageNeedsAtLeastOneService() {
        TravelContract contract = contract(HolidayType.DYNAMIC_PACKAGE);

        assertThatThrownBy(contract::checkOffer)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Dynamiczne pakietowanie wymaga zamówienia co najmniej jednej usługi");

        contract.addItem(carHire, 1, ItemCharge.EXTRA);
        assertThatCode(contract::checkOffer).doesNotThrowAnyException();
    }

    @Test
    void otherHolidayTypesMayHaveNoServices() {
        assertThatCode(() -> contract(HolidayType.CRUISE).checkOffer()).doesNotThrowAnyException();
        assertThatCode(() -> contract(HolidayType.ALL_INCLUSIVE).checkOffer()).doesNotThrowAnyException();
    }

    @Test
    void snackLimitOnCruiseIsTwoPerPersonPerDay() {
        TravelContract contract = contract(HolidayType.CRUISE);
        // Klient solo, 8 dni: 2 × 8 × 1 = 16 przekąsek w cenie.
        contract.addItem(snacks, 16, ItemCharge.INCLUDED);
        assertThatCode(contract::checkOffer).doesNotThrowAnyException();

        contract.changeItemQuantity(contract.getItems().get(0), 17);

        assertThatThrownBy(contract::checkOffer)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Przekąski")
                .hasMessageContaining("17 szt.")
                .hasMessageContaining("limit wynosi 16");
    }

    @Test
    void limitGrowsWithCompanions() {
        TravelContract contract = contract(HolidayType.CRUISE);
        contract.addCompanion(jan);
        contract.addItem(snacks, 32, ItemCharge.INCLUDED);

        assertThatCode(contract::checkOffer).doesNotThrowAnyException();
        assertThat(contract.participantsCount()).isEqualTo(2);
    }

    @Test
    void snacksAboveLimitCanBeAddedAsExtra() {
        TravelContract contract = contract(HolidayType.CRUISE);
        contract.addItem(snacks, 16, ItemCharge.INCLUDED);
        contract.addItem(snacks, 4, ItemCharge.EXTRA);

        assertThatCode(contract::checkOffer).doesNotThrowAnyException();
        assertThat(contract.extrasAmount()).isEqualTo(new BigDecimal("60.00"));
    }

    @Test
    void limitDoesNotApplyToExtraSnacksInAllInclusive() {
        TravelContract contract = contract(HolidayType.ALL_INCLUSIVE);

        assertThatThrownBy(() -> contract.addItem(snacks, 1, ItemCharge.EXTRA))
                .isInstanceOf(IllegalArgumentException.class);
        contract.addItem(snacks, 500, ItemCharge.INCLUDED);
        assertThatCode(contract::checkOffer).doesNotThrowAnyException();
    }

    @Test
    void changingHolidayTypeIsCaughtByCheckOffer() {
        TravelContract contract = contract(HolidayType.CRUISE);
        contract.addItem(fitness, 1, ItemCharge.EXTRA);

        contract.changeHolidayType(HolidayType.ALL_INCLUSIVE);

        assertThatThrownBy(contract::checkOffer)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zawsze w cenie");
    }
}

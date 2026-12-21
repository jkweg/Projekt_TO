package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.person.Person;

/** Portfel pasażera wycieczkowca: pokrywa usługi dodatkowo płatne, kwotę ponad portfel klient dopłaca. */
class PassengerWalletTest {

    private static final TravelPeriod JULY = new TravelPeriod(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));

    private TravelAgency agency;
    private Person anna;
    private PriceListEntry fitness;
    private PriceListEntry massage;

    @BeforeEach
    void setUp() {
        agency = new TravelAgency("Słoneczne Podróże");
        anna = new Person("Anna", "Kowalska");
        fitness = new PriceListEntry(new TravelService("Fitness"), new BigDecimal("50"));
        massage = new PriceListEntry(new TravelService("Masaż"), new BigDecimal("120"));
    }

    private TravelContract cruise(String wallet) {
        TravelContract contract = new TravelContract("M2/001", agency, anna, HolidayType.CRUISE, JULY, "Gdynia",
                new BigDecimal("2400"));
        contract.changePassengerWallet(new BigDecimal(wallet));
        return contract;
    }

    @Test
    void contractWithoutWalletBehavesAsInM1() {
        TravelContract contract = cruise("0");
        contract.addItem(fitness, 2, ItemCharge.EXTRA);

        assertThat(contract.getPassengerWallet()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.walletUsed()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.surcharge()).isEqualTo(new BigDecimal("100.00"));
        assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void newContractHasEmptyWallet() {
        TravelContract contract = new TravelContract("M2/001", agency, anna, HolidayType.CRUISE, JULY, "Gdynia",
                new BigDecimal("2400"));

        assertThat(contract.getPassengerWallet()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
    }

    @Test
    void walletCoversExtraServicesFullyWhenLargeEnough() {
        TravelContract contract = cruise("1000");
        contract.addItem(fitness, 2, ItemCharge.EXTRA);

        assertThat(contract.extrasAmount()).isEqualTo(new BigDecimal("100.00"));
        assertThat(contract.walletUsed()).isEqualTo(new BigDecimal("100.00"));
        assertThat(contract.walletRemaining()).isEqualTo(new BigDecimal("900.00"));
        assertThat(contract.surcharge()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
    }

    @Test
    void customerPaysOnlyAmountAboveWallet() {
        TravelContract contract = cruise("1000");
        contract.addItem(fitness, 10, ItemCharge.EXTRA);   // 500 zł
        contract.addItem(massage, 6, ItemCharge.EXTRA);    // 720 zł

        assertThat(contract.extrasAmount()).isEqualTo(new BigDecimal("1220.00"));
        assertThat(contract.walletUsed()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(contract.walletRemaining()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.surcharge()).isEqualTo(new BigDecimal("220.00"));
        assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2620.00"));
    }

    @Test
    void servicesIncludedInPriceDoNotUseWallet() {
        TravelContract contract = cruise("1000");
        contract.addItem(fitness, 5, ItemCharge.INCLUDED);

        assertThat(contract.walletUsed()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.walletRemaining()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void walletMustNotBeNegative() {
        TravelContract contract = cruise("1000");

        assertThatThrownBy(() -> contract.changePassengerWallet(new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Portfel pasażera");
        assertThat(contract.getPassengerWallet()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void missingWalletMeansZero() {
        TravelContract contract = cruise("1000");

        contract.changePassengerWallet(null);

        assertThat(contract.getPassengerWallet()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void walletIsAllowedOnlyOnCruise() {
        TravelContract contract = new TravelContract("M2/001", agency, anna, HolidayType.ALL_INCLUSIVE, JULY,
                "Rodos", new BigDecimal("3000"));
        contract.changePassengerWallet(new BigDecimal("1000"));

        assertThatThrownBy(contract::checkOffer)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Portfel pasażera jest dostępny tylko")
                .hasMessageContaining("Wycieczkowiec");

        contract.changePassengerWallet(BigDecimal.ZERO);
        contract.checkOffer();
    }

    @Test
    void draftWithoutWalletMeansZero() {
        ContractDraft old = new ContractDraft("X", 1L, 1L, HolidayType.CRUISE, JULY.startDate(), JULY.endDate(),
                "Gdynia", BigDecimal.TEN, null, null);

        assertThat(old.passengerWallet()).isEqualTo(BigDecimal.ZERO);
        assertThat(old.items()).isEmpty();
    }
}

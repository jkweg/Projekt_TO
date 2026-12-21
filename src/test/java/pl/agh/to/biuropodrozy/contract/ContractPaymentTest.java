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

/** Wpłaty, saldo i status rozliczenia umowy (bez Springa i bazy). */
class ContractPaymentTest {

    private static final TravelPeriod JULY = new TravelPeriod(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));
    private static final LocalDate JUNE_1 = LocalDate.of(2027, 6, 1);
    private static final LocalDate JUNE_15 = LocalDate.of(2027, 6, 15);

    private TravelContract contract;

    @BeforeEach
    void setUp() {
        contract = new TravelContract("M2/001", new TravelAgency("Słoneczne Podróże"), new Person("Anna", "Kowalska"),
                HolidayType.CRUISE, JULY, "Gdynia", new BigDecimal("2400"));
        contract.addItem(new PriceListEntry(new TravelService("Fitness"), new BigDecimal("50")), 2, ItemCharge.EXTRA);
    }

    @Test
    void newContractIsUnpaid() {
        assertThat(contract.getPayments()).isEmpty();
        assertThat(contract.totalPaid()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.balance()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void partialPaymentLeavesBalance() {
        contract.recordPayment(new BigDecimal("1000"), JUNE_1, "Zaliczka");

        assertThat(contract.totalPaid()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(contract.balance()).isEqualTo(new BigDecimal("1500.00"));
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.PARTIAL);
    }

    @Test
    void fullPaymentInInstalmentsMakesContractPaid() {
        contract.recordPayment(new BigDecimal("1000"), JUNE_1, "Zaliczka");
        contract.recordPayment(new BigDecimal("1500"), JUNE_15, null);

        assertThat(contract.totalPaid()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(contract.balance()).isEqualTo(new BigDecimal("0.00"));
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.PAID);
    }

    @Test
    void paymentAboveAmountDueIsOverpayment() {
        contract.recordPayment(new BigDecimal("2600"), JUNE_1, null);

        assertThat(contract.balance()).isEqualTo(new BigDecimal("-100.00"));
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.OVERPAID);
    }

    @Test
    void orderingExtraAfterPaymentReducesPaidStatus() {
        contract.recordPayment(new BigDecimal("2500"), JUNE_1, null);
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.PAID);

        contract.addItem(new PriceListEntry(new TravelService("Masaż"), new BigDecimal("120")), 1, ItemCharge.EXTRA);

        assertThat(contract.balance()).isEqualTo(new BigDecimal("120.00"));
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.PARTIAL);
    }

    @Test
    void contractWithZeroAmountDueIsPaidWithoutPayments() {
        TravelContract free = new TravelContract("M2/002", new TravelAgency("Biuro"), new Person("Jan", "Nowak"),
                HolidayType.ALL_INCLUSIVE, JULY, "Rodos", BigDecimal.ZERO);

        assertThat(free.paymentStatus()).isEqualTo(PaymentStatus.PAID);
    }

    @Test
    void paymentAmountMustBePositiveWithGroszePrecision() {
        assertThatThrownBy(() -> contract.recordPayment(BigDecimal.ZERO, JUNE_1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("większa od zera");
        assertThatThrownBy(() -> contract.recordPayment(new BigDecimal("-5"), JUNE_1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Kwota wpłaty");
        assertThatThrownBy(() -> contract.recordPayment(new BigDecimal("10.005"), JUNE_1, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("miejsca po przecinku");
        assertThatThrownBy(() -> contract.recordPayment(null, JUNE_1, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(contract.getPayments()).isEmpty();
    }

    @Test
    void paymentDateIsRequired() {
        assertThatThrownBy(() -> contract.recordPayment(BigDecimal.TEN, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Data wpłaty");
    }

    @Test
    void descriptionIsTrimmedOptionalAndLimited() {
        Payment withText = contract.recordPayment(BigDecimal.TEN, JUNE_1, "  Przelew  ");
        Payment blank = contract.recordPayment(BigDecimal.TEN, JUNE_1, "   ");

        assertThat(withText.getDescription()).isEqualTo("Przelew");
        assertThat(blank.getDescription()).isNull();
        assertThatThrownBy(() -> contract.recordPayment(BigDecimal.TEN, JUNE_1, "x".repeat(201)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Opis wpłaty");
    }

    @Test
    void paymentCanBeRemovedOnlyFromItsOwnContract() {
        Payment payment = contract.recordPayment(new BigDecimal("500"), JUNE_1, null);
        TravelContract other = new TravelContract("M2/003", new TravelAgency("Biuro"), new Person("Jan", "Nowak"),
                HolidayType.ALL_INCLUSIVE, JULY, "Rodos", BigDecimal.TEN);

        assertThatThrownBy(() -> other.removePayment(payment)).isInstanceOf(IllegalArgumentException.class);
        contract.removePayment(payment);

        assertThat(contract.getPayments()).isEmpty();
        assertThat(contract.paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void walletCoveredExtrasDoNotChangeAmountDue() {
        contract.changePassengerWallet(new BigDecimal("1000"));

        assertThat(contract.balance()).isEqualTo(new BigDecimal("2400.00"));
    }
}

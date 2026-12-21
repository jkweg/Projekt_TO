package pl.agh.to.biuropodrozy.accounting;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.contract.TravelPeriod;
import pl.agh.to.biuropodrozy.person.Person;

/** Sumowanie rozliczeń wielu umów (bez Springa i bazy). */
class AccountingTotalsTest {

    private static final TravelPeriod JULY = new TravelPeriod(LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17));
    private static final LocalDate JUNE_1 = LocalDate.of(2027, 6, 1);

    private static TravelContract contract(String number, String basePrice) {
        return new TravelContract(number, new TravelAgency("Biuro"), new Person("Anna", "Kowalska"),
                HolidayType.ALL_INCLUSIVE, JULY, "Rodos", new BigDecimal(basePrice));
    }

    @Test
    void noContractsGiveZeros() {
        AccountingTotals totals = AccountingTotals.of(List.of());

        assertThat(totals.contractCount()).isZero();
        assertThat(totals.due()).isEqualTo(new BigDecimal("0.00"));
        assertThat(totals.outstanding()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void totalsSeparateOutstandingFromOverpaid() {
        TravelContract unpaid = contract("A/1", "1000");
        TravelContract partial = contract("A/2", "2000");
        partial.recordPayment(new BigDecimal("500"), JUNE_1, null);
        TravelContract overpaid = contract("A/3", "300");
        overpaid.recordPayment(new BigDecimal("350"), JUNE_1, null);

        AccountingTotals totals = AccountingTotals.of(List.of(unpaid, partial, overpaid));

        assertThat(totals.contractCount()).isEqualTo(3);
        assertThat(totals.due()).isEqualTo(new BigDecimal("3300.00"));
        assertThat(totals.paid()).isEqualTo(new BigDecimal("850.00"));
        assertThat(totals.outstanding()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(totals.overpaid()).isEqualTo(new BigDecimal("50.00"));
    }
}

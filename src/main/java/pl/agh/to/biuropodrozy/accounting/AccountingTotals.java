package pl.agh.to.biuropodrozy.accounting;

import java.math.BigDecimal;
import java.util.Collection;
import pl.agh.to.biuropodrozy.common.MoneyRules;
import pl.agh.to.biuropodrozy.contract.TravelContract;

/**
 * Podsumowanie rozliczeń wybranych umów: łączna należność, wpłaty, kwota do zapłaty
 * (suma dodatnich sald) i nadpłaty (suma ujemnych sald, jako liczba dodatnia).
 */
public record AccountingTotals(int contractCount, BigDecimal due, BigDecimal paid,
                               BigDecimal outstanding, BigDecimal overpaid) {

    public static AccountingTotals of(Collection<TravelContract> contracts) {
        BigDecimal zero = BigDecimal.ZERO.setScale(MoneyRules.SCALE);
        BigDecimal due = zero;
        BigDecimal paid = zero;
        BigDecimal outstanding = zero;
        BigDecimal overpaid = zero;
        for (TravelContract contract : contracts) {
            due = due.add(contract.totalAmount());
            paid = paid.add(contract.totalPaid());
            BigDecimal balance = contract.balance();
            if (balance.signum() > 0) {
                outstanding = outstanding.add(balance);
            } else {
                overpaid = overpaid.add(balance.negate());
            }
        }
        return new AccountingTotals(contracts.size(), due, paid, outstanding, overpaid);
    }
}

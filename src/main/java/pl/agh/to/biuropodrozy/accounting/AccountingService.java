package pl.agh.to.biuropodrozy.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.PaymentStatus;
import pl.agh.to.biuropodrozy.contract.TravelContract;

/**
 * Księgowość: zestawienie rozliczeń wszystkich umów oraz rejestrowanie wpłat klientów.
 * Księgowość widzi wszystkie umowy, ale zmienia tylko wpłaty; dane umów edytuje biuro.
 */
@Service
@Transactional(readOnly = true)
public class AccountingService {

    private final ContractService contracts;

    public AccountingService(ContractService contracts) {
        this.contracts = contracts;
    }

    /** Umowy do rozliczenia, posortowane po numerze; {@code status == null} oznacza wszystkie. */
    public List<TravelContract> statements(PaymentStatus status) {
        return contracts.findAll().stream()
                .filter(contract -> status == null || contract.paymentStatus() == status)
                .toList();
    }

    public AccountingTotals totals(List<TravelContract> statements) {
        return AccountingTotals.of(statements);
    }

    public TravelContract statement(Long contractId) {
        return contracts.get(contractId);
    }

    @Transactional
    public TravelContract recordPayment(Long contractId, BigDecimal amount, LocalDate paidOn, String description) {
        return contracts.recordPayment(contractId, amount, paidOn, description);
    }

    @Transactional
    public TravelContract removePayment(Long contractId, Long paymentId) {
        return contracts.removePayment(contractId, paymentId);
    }
}

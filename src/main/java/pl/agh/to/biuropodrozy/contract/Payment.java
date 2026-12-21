package pl.agh.to.biuropodrozy.contract;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import pl.agh.to.biuropodrozy.common.MoneyRules;
import pl.agh.to.biuropodrozy.common.TextRules;

/**
 * Wpłata klienta na poczet umowy, zaksięgowana przez księgowość.
 *
 * <p>Wpłata należy do umowy (powstaje wyłącznie przez {@link TravelContract#recordPayment}) i znika
 * razem z nią. Księgowość zapisuje wpłaty, a saldo i status rozliczenia wynikają z należności umowy
 * i sumy wpłat, więc nie są przechowywane w bazie.
 */
@Entity
@Table(name = "contract_payment", check = @CheckConstraint(name = "ck_contract_payment_amount",
        constraint = "amount > 0"))
public class Payment {

    public static final int DESCRIPTION_MAX_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private TravelContract contract;

    @Column(nullable = false, precision = MoneyRules.PRECISION, scale = MoneyRules.SCALE)
    private BigDecimal amount;

    @Column(name = "paid_on", nullable = false)
    private LocalDate paidOn;

    @Column(length = DESCRIPTION_MAX_LENGTH)
    private String description;

    /** Wymagany przez JPA. */
    protected Payment() {
    }

    Payment(TravelContract contract, BigDecimal amount, LocalDate paidOn, String description) {
        this.contract = Objects.requireNonNull(contract, "Wpłata musi należeć do umowy.");
        this.amount = validAmount(amount);
        if (paidOn == null) {
            throw new IllegalArgumentException("Pole „Data wpłaty” jest wymagane.");
        }
        this.paidOn = paidOn;
        this.description = TextRules.optionalText(description, "Opis wpłaty", DESCRIPTION_MAX_LENGTH);
    }

    /** Kwota wpłaty z dokładnością do grosza; musi być dodatnia. */
    static BigDecimal validAmount(BigDecimal amount) {
        BigDecimal valid = MoneyRules.requireNonNegativeAmount(amount, "Kwota wpłaty");
        if (valid.signum() == 0) {
            throw new IllegalArgumentException("Kwota wpłaty musi być większa od zera.");
        }
        return valid;
    }

    public Long getId() {
        return id;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getPaidOn() {
        return paidOn;
    }

    /** Opis wpłaty (np. „zaliczka”, „przelew”) albo {@code null}. */
    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return "Payment[" + amount + " @ " + paidOn + "]";
    }
}

package pl.agh.to.biuropodrozy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import pl.agh.to.biuropodrozy.common.MoneyRules;

/**
 * Bieżąca cena jednostkowa usługi w PLN. Każda usługa ma najwyżej jedną pozycję cennika.
 *
 * <p>Cennik określa cenę dla nowych zamówień. Pozycja umowy kopiuje cenę w chwili wyboru,
 * więc zmiana lub usunięcie pozycji cennika nie zmienia kwot zawartych już umów.
 */
@Entity
@Table(name = "price_list_entry")
public class PriceListEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false, unique = true)
    private TravelService service;

    @Column(name = "unit_price", nullable = false, precision = MoneyRules.PRECISION, scale = MoneyRules.SCALE)
    private BigDecimal unitPrice;

    /** Wymagany przez JPA. */
    protected PriceListEntry() {
    }

    public PriceListEntry(TravelService service, BigDecimal unitPrice) {
        this.service = Objects.requireNonNull(service, "Pozycja cennika musi wskazywać usługę.");
        this.unitPrice = validPrice(unitPrice);
    }

    public void changePrice(BigDecimal newUnitPrice) {
        this.unitPrice = validPrice(newUnitPrice);
    }

    public Long getId() {
        return id;
    }

    public TravelService getService() {
        return service;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    private static BigDecimal validPrice(BigDecimal price) {
        return MoneyRules.requireNonNegativeAmount(price, "Cena jednostkowa");
    }

    @Override
    public String toString() {
        return "PriceListEntry[id=" + id + ", unitPrice=" + unitPrice + "]";
    }
}

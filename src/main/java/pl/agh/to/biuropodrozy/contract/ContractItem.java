package pl.agh.to.biuropodrozy.contract;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.common.MoneyRules;
import pl.agh.to.biuropodrozy.common.TextRules;

/**
 * Pozycja umowy: usługa zamówiona przez klienta.
 *
 * <p>Pozycja przechowuje nazwę i cenę jednostkową z chwili wyboru usługi. Późniejsza zmiana
 * cennika lub nazwy w katalogu nie zmienia więc należności z zawartej umowy.
 * Pozycje tworzy wyłącznie {@link TravelContract#addItem}, który pobiera cenę z cennika.
 * Klasa nie ma metody zmieniającej cenę: z zewnątrz można zmienić tylko ilość, i to przez umowę.
 */
@Entity
@Table(name = "contract_item", check = {
        @CheckConstraint(name = "ck_contract_item_quantity",
                constraint = "quantity between 1 and " + ContractItem.MAX_QUANTITY),
        @CheckConstraint(name = "ck_contract_item_price", constraint = "agreed_unit_price >= 0")
})
public class ContractItem {

    public static final int MAX_QUANTITY = 9_999;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private TravelContract contract;

    @ManyToOne(optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private TravelService service;

    @Column(name = "service_name", nullable = false, length = TravelService.NAME_MAX_LENGTH)
    private String serviceName;

    @Column(name = "agreed_unit_price", nullable = false,
            precision = MoneyRules.PRECISION, scale = MoneyRules.SCALE)
    private BigDecimal agreedUnitPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ItemCharge charge;

    @Column(nullable = false)
    private int quantity;

    /** Wymagany przez JPA. */
    protected ContractItem() {
    }

    ContractItem(TravelContract contract, TravelService service, BigDecimal agreedUnitPrice,
                 int quantity, ItemCharge charge) {
        this(contract, service, Objects.requireNonNull(service, "Pozycja umowy musi wskazywać usługę.").getName(),
                agreedUnitPrice, quantity, charge);
    }

    /**
     * Pozycja z nazwą usługi zapamiętaną w chwili zamówienia (może różnić się od obecnej nazwy w katalogu).
     */
    ContractItem(TravelContract contract, TravelService service, String serviceName, BigDecimal agreedUnitPrice,
                 int quantity, ItemCharge charge) {
        this.contract = Objects.requireNonNull(contract, "Pozycja musi należeć do umowy.");
        this.service = Objects.requireNonNull(service, "Pozycja umowy musi wskazywać usługę.");
        this.serviceName = TextRules.requireText(serviceName, "Nazwa usługi", TravelService.NAME_MAX_LENGTH);
        this.agreedUnitPrice = MoneyRules.requireNonNegativeAmount(agreedUnitPrice, "Cena jednostkowa");
        if (charge == null) {
            throw new IllegalArgumentException("Pole „Rozliczenie usługi” jest wymagane.");
        }
        this.charge = charge;
        this.quantity = validQuantity(quantity);
    }

    void changeQuantity(int newQuantity) {
        this.quantity = validQuantity(newQuantity);
    }

    /**
     * Kwota, o którą pozycja zwiększa należność: ilość × cena dla usług płatnych, 0 zł dla usług w cenie.
     * Ilość jest liczbą jednostek łącznie (dwa wejścia na fitness = ilość 2).
     */
    public BigDecimal subtotal() {
        if (charge == ItemCharge.INCLUDED) {
            return BigDecimal.ZERO.setScale(MoneyRules.SCALE);
        }
        return agreedUnitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public boolean isIncludedInPrice() {
        return charge == ItemCharge.INCLUDED;
    }

    public Long getId() {
        return id;
    }

    /** Umowa, do której należy pozycja (potrzebna np. w zestawieniach zamówień dla wykonawców). */
    public TravelContract getContract() {
        return contract;
    }

    public TravelService getService() {
        return service;
    }

    public String getServiceName() {
        return serviceName;
    }

    public BigDecimal getAgreedUnitPrice() {
        return agreedUnitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public ItemCharge getCharge() {
        return charge;
    }

    private static int validQuantity(int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "Ilość musi być liczbą całkowitą od 1 do " + MAX_QUANTITY + ".");
        }
        return quantity;
    }

    @Override
    public String toString() {
        return "ContractItem[" + serviceName + " x" + quantity + " @ " + agreedUnitPrice + ", " + charge + "]";
    }
}

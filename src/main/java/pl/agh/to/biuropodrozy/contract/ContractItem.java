package pl.agh.to.biuropodrozy.contract;

import java.math.BigDecimal;
import java.util.Objects;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.common.MoneyRules;

/**
 * Pozycja umowy: usługa zamówiona przez klienta.
 *
 * <p>Pozycja przechowuje nazwę i cenę jednostkową z chwili wyboru usługi. Późniejsza zmiana
 * cennika lub nazwy w katalogu nie zmienia więc należności z zawartej umowy.
 * Pozycje tworzy wyłącznie {@link TravelContract#addItem}, który pobiera cenę z cennika.
 */
public class ContractItem {

    public static final int MAX_QUANTITY = 9_999;

    private final TravelService service;
    private final String serviceName;
    private final BigDecimal agreedUnitPrice;
    private final ItemCharge charge;
    private int quantity;

    ContractItem(TravelService service, BigDecimal agreedUnitPrice, int quantity, ItemCharge charge) {
        this.service = Objects.requireNonNull(service, "Pozycja umowy musi wskazywać usługę.");
        this.serviceName = service.getName();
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

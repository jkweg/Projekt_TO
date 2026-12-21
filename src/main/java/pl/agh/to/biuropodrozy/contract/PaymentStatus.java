package pl.agh.to.biuropodrozy.contract;

/** Stan rozliczenia umowy: porównanie należności z sumą wpłat. */
public enum PaymentStatus {

    UNPAID("Nieopłacona"),
    PARTIAL("Częściowo opłacona"),
    PAID("Opłacona"),
    OVERPAID("Nadpłata");

    private final String displayName;

    PaymentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}

package pl.agh.to.biuropodrozy.contract;

/**
 * Sposób rozliczenia pozycji umowy.
 */
public enum ItemCharge {

    /** Usługa wliczona w cenę bazową: widoczna na umowie, zwiększa należność o 0 zł. */
    INCLUDED("W cenie"),

    /** Usługa dodatkowo płatna: zwiększa należność o ilość × uzgodniona cena jednostkowa. */
    EXTRA("Dodatkowo płatna");

    private final String displayName;

    ItemCharge(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}

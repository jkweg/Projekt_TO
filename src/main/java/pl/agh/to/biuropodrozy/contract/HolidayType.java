package pl.agh.to.biuropodrozy.contract;

/**
 * Forma wypoczynku wybrana w umowie. W bazie i w CSV zapisywana jest nazwa stałej (np. CRUISE).
 *
 * <p>Szczegółowe reguły usług dla każdej formy zostaną ustalone w kamieniu milowym m2.
 * W m1 typ jest zapisywany na umowie i wpływa na opis pola „miejsce”.
 */
public enum HolidayType {

    ALL_INCLUSIVE("All Inclusive", "Miejsce wypoczynku"),
    CRUISE("Wycieczkowiec", "Port rozpoczęcia rejsu"),
    DYNAMIC_PACKAGE("Dynamiczne pakietowanie", "Miejsce wypoczynku");

    private final String displayName;
    private final String placeLabel;

    HolidayType(String displayName, String placeLabel) {
        this.displayName = displayName;
        this.placeLabel = placeLabel;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * Podpis pola „miejsce” na umowie. Dla rejsu miejscem jest port, z którego statek wypływa.
     */
    public String placeLabel() {
        return placeLabel;
    }
}

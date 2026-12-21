package pl.agh.to.biuropodrozy.provider;

/**
 * Rodzaj wykonawcy usług, czyli kolumna „Wykonawca” z tabeli opcji wypoczynku.
 *
 * <p>Wykonawcy zewnętrzni (linie lotnicze, ubezpieczyciel, wypożyczalnia aut, lokalne firmy
 * wycieczkowe) dostają listę zamówień, które ich dotyczą. Hotel lub statek, restauracja, SPA
 * i statek realizują usługi na miejscu w ramach oferty biura; zewnętrzni stają się dopiero
 * w dynamicznym pakietowaniu, gdzie „wszystko realizują firmy zewnętrzne”.
 */
public enum ProviderType {

    AIRLINE("Linie lotnicze", true),
    HOTEL_OR_SHIP("Hotel / statek", false),
    RESTAURANT("Restauracja", false),
    SPA("SPA", false),
    LOCAL_TOURS("Lokalna firma wycieczkowa", true),
    INSURER("Ubezpieczyciel", true),
    SHIP("Statek", false),
    CAR_RENTAL("Wypożyczalnia samochodów", true);

    private final String displayName;
    private final boolean external;

    ProviderType(String displayName, boolean external) {
        this.displayName = displayName;
        this.external = external;
    }

    public String displayName() {
        return displayName;
    }

    /** Czy wykonawca tego rodzaju jest firmą zewnętrzną niezależnie od formy wypoczynku. */
    public boolean isExternal() {
        return external;
    }
}

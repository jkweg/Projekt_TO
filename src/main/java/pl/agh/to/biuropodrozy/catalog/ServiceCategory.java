package pl.agh.to.biuropodrozy.catalog;

import java.util.Arrays;
import java.util.List;
import pl.agh.to.biuropodrozy.provider.ProviderType;

/**
 * Kategoria usługi: wiersz tabeli opcji wypoczynku („Samolot”, „Posiłki”, „Fitness”...).
 *
 * <p>Kategoria wskazuje rodzaj wykonawcy, który realizuje usługi tej kategorii, oraz (w pakiecie
 * contract, klasa {@code OfferRules}) decyduje, czy usługa jest w cenie, płatna albo niedostępna
 * w danej formie wypoczynku.
 *
 * <p>„Portfel pasażera” jest wierszem tabeli oferty, ale nie usługą z katalogu: to kwota zapisana
 * na umowie wycieczkowca. Dlatego nie można go przypisać usłudze ({@link #isServiceCategory()}).
 */
public enum ServiceCategory {

    FLIGHT("Samolot", ProviderType.AIRLINE),
    ACCOMMODATION("Pokój w hotelu lub kabina", ProviderType.HOTEL_OR_SHIP),
    MEALS("Posiłki", ProviderType.RESTAURANT),
    SNACKS("Przekąski", ProviderType.RESTAURANT),
    DRINKS("Drinki", ProviderType.RESTAURANT),
    FITNESS("Fitness", ProviderType.SPA),
    MASSAGE("Masaż", ProviderType.SPA),
    POOL_BEACH("Basen/plaża", ProviderType.HOTEL_OR_SHIP),
    EXCURSIONS("Wycieczki", ProviderType.LOCAL_TOURS),
    SHOP("Sklep na statku lub w hotelu", ProviderType.HOTEL_OR_SHIP),
    INSURANCE("Ubezpieczenie podstawowe", ProviderType.INSURER),
    PASSENGER_WALLET("Portfel pasażera", ProviderType.SHIP),
    CAR_RENTAL("Wypożyczenie samochodu", ProviderType.CAR_RENTAL);

    private final String displayName;
    private final ProviderType providerType;

    ServiceCategory(String displayName, ProviderType providerType) {
        this.displayName = displayName;
        this.providerType = providerType;
    }

    public String displayName() {
        return displayName;
    }

    /** Rodzaj wykonawcy, który realizuje usługi tej kategorii (kolumna „Wykonawca” tabeli oferty). */
    public ProviderType providerType() {
        return providerType;
    }

    /** Czy usługa z katalogu może należeć do tej kategorii (portfel pasażera nie jest usługą). */
    public boolean isServiceCategory() {
        return this != PASSENGER_WALLET;
    }

    /** Kategorie, które można wybrać dla usługi z katalogu, w kolejności tabeli oferty. */
    public static List<ServiceCategory> forServices() {
        return Arrays.stream(values()).filter(ServiceCategory::isServiceCategory).toList();
    }
}

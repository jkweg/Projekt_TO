package pl.agh.to.biuropodrozy.contract;

import java.util.Arrays;
import java.util.List;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;

/**
 * Forma wypoczynku wybrana w umowie. W bazie i w CSV zapisywana jest nazwa stałej (np. CRUISE).
 *
 * <p>Forma wypoczynku wyznacza opis pola „miejsce” oraz (od m2) reguły usług: dla każdej kategorii
 * usługi {@link #ruleFor(ServiceCategory)} mówi, czy usługa jest w cenie, płatna, zamawiana osobno
 * czy niedostępna. Reguły pochodzą z tabeli opcji wypoczynku w zadaniu m2 (klasa {@code OfferRules}).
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

    /** Reguła oferty dla usług danej kategorii w tej formie wypoczynku. */
    public OfferRule ruleFor(ServiceCategory category) {
        return OfferRules.ruleFor(this, category);
    }

    /** Czy umowa tej formy wypoczynku ma portfel pasażera (w tabeli oferty: tylko wycieczkowiec). */
    public boolean hasPassengerWallet() {
        return ruleFor(ServiceCategory.PASSENGER_WALLET).isAvailable();
    }

    /**
     * Czy umowa musi zawierać co najmniej jedną zamówioną usługę. Dynamiczne pakietowanie to
     * zestaw opcji wybranych przez klienta, więc pusty pakiet nie ma sensu.
     */
    public boolean requiresOrderedService() {
        return this == DYNAMIC_PACKAGE;
    }

    /** Kategorie usług dostępne w tej formie wypoczynku, w kolejności tabeli oferty. */
    public List<ServiceCategory> availableCategories() {
        return ServiceCategory.forServices().stream().filter(c -> ruleFor(c).isAvailable()).toList();
    }

    /** Wszystkie formy wypoczynku jako lista (wygodne w widokach i testach). */
    public static List<HolidayType> all() {
        return Arrays.asList(values());
    }
}

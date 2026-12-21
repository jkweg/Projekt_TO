package pl.agh.to.biuropodrozy.contract;

import static pl.agh.to.biuropodrozy.contract.OfferRule.included;
import static pl.agh.to.biuropodrozy.contract.OfferRule.includedPerDay;
import static pl.agh.to.biuropodrozy.contract.OfferRule.notApplicable;
import static pl.agh.to.biuropodrozy.contract.OfferRule.orderable;
import static pl.agh.to.biuropodrozy.contract.OfferRule.paid;

import java.util.EnumMap;
import java.util.Map;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;

/**
 * Tabela opcji wypoczynku z zadania m2: dla każdej kategorii usługi i formy wypoczynku jedna reguła.
 * Kolumny to All Inclusive, Wycieczkowiec i Dynamiczne pakietowanie; kolumna „Wykonawca” jest
 * zapisana w {@link ServiceCategory#providerType()}.
 *
 * <p>Tabela jest w jednym miejscu, aby zmiana oferty nie wymagała zmian w walidacji ani w widokach.
 */
final class OfferRules {

    private static final Map<ServiceCategory, Map<HolidayType, OfferRule>> TABLE = new EnumMap<>(ServiceCategory.class);

    static {
        //                                        All Inclusive    Wycieczkowiec         Dynamiczne pakietowanie
        row(ServiceCategory.FLIGHT,           included(),      orderable(),          orderable());
        row(ServiceCategory.ACCOMMODATION,    included(),      included(),           orderable());
        row(ServiceCategory.MEALS,            included(),      included(),           orderable());
        row(ServiceCategory.SNACKS,           included(),      includedPerDay(2),    notApplicable());
        row(ServiceCategory.DRINKS,           included(),      includedPerDay(3),    notApplicable());
        row(ServiceCategory.FITNESS,          included(),      paid(),               notApplicable());
        row(ServiceCategory.MASSAGE,          paid(),          paid(),               notApplicable());
        row(ServiceCategory.POOL_BEACH,       included(),      included(),           notApplicable());
        row(ServiceCategory.EXCURSIONS,       paid(),          paid(),               orderable());
        row(ServiceCategory.SHOP,             paid(),          paid(),               notApplicable());
        row(ServiceCategory.INSURANCE,        included(),      included(),           orderable());
        row(ServiceCategory.PASSENGER_WALLET, notApplicable(), included(),           notApplicable());
        row(ServiceCategory.CAR_RENTAL,       notApplicable(), notApplicable(),      orderable());
    }

    private OfferRules() {
    }

    private static void row(ServiceCategory category, OfferRule allInclusive, OfferRule cruise, OfferRule dynamic) {
        Map<HolidayType, OfferRule> rules = new EnumMap<>(HolidayType.class);
        rules.put(HolidayType.ALL_INCLUSIVE, allInclusive);
        rules.put(HolidayType.CRUISE, cruise);
        rules.put(HolidayType.DYNAMIC_PACKAGE, dynamic);
        TABLE.put(category, rules);
    }

    static OfferRule ruleFor(HolidayType type, ServiceCategory category) {
        return TABLE.get(category).get(type);
    }
}

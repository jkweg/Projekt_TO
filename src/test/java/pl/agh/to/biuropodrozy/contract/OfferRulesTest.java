package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.contract.OfferRule.Kind;

/** Tabela opcji wypoczynku z zadania m2, sprawdzana wiersz po wierszu. */
class OfferRulesTest {

    private static void assertRow(ServiceCategory category, Kind allInclusive, Kind cruise, Kind dynamic) {
        assertThat(HolidayType.ALL_INCLUSIVE.ruleFor(category).kind()).as(category + " All Inclusive").isEqualTo(allInclusive);
        assertThat(HolidayType.CRUISE.ruleFor(category).kind()).as(category + " Wycieczkowiec").isEqualTo(cruise);
        assertThat(HolidayType.DYNAMIC_PACKAGE.ruleFor(category).kind()).as(category + " Dynamiczne").isEqualTo(dynamic);
    }

    @Test
    void flightIsIncludedInAllInclusiveAndOrderableElsewhere() {
        assertRow(ServiceCategory.FLIGHT, Kind.INCLUDED, Kind.ORDERABLE, Kind.ORDERABLE);
    }

    @Test
    void accommodationAndMealsAreIncludedUnlessPackageIsDynamic() {
        assertRow(ServiceCategory.ACCOMMODATION, Kind.INCLUDED, Kind.INCLUDED, Kind.ORDERABLE);
        assertRow(ServiceCategory.MEALS, Kind.INCLUDED, Kind.INCLUDED, Kind.ORDERABLE);
    }

    @Test
    void snacksAndDrinksHaveDailyLimitOnCruise() {
        assertRow(ServiceCategory.SNACKS, Kind.INCLUDED, Kind.INCLUDED_PER_DAY, Kind.NOT_APPLICABLE);
        assertRow(ServiceCategory.DRINKS, Kind.INCLUDED, Kind.INCLUDED_PER_DAY, Kind.NOT_APPLICABLE);
        assertThat(HolidayType.CRUISE.ruleFor(ServiceCategory.SNACKS).perPersonPerDay()).isEqualTo(2);
        assertThat(HolidayType.CRUISE.ruleFor(ServiceCategory.DRINKS).perPersonPerDay()).isEqualTo(3);
    }

    @Test
    void fitnessIsPaidOnCruiseAndMassageIsPaidWhereAvailable() {
        assertRow(ServiceCategory.FITNESS, Kind.INCLUDED, Kind.PAID, Kind.NOT_APPLICABLE);
        assertRow(ServiceCategory.MASSAGE, Kind.PAID, Kind.PAID, Kind.NOT_APPLICABLE);
    }

    @Test
    void poolShopExcursionsAndInsurance() {
        assertRow(ServiceCategory.POOL_BEACH, Kind.INCLUDED, Kind.INCLUDED, Kind.NOT_APPLICABLE);
        assertRow(ServiceCategory.SHOP, Kind.PAID, Kind.PAID, Kind.NOT_APPLICABLE);
        assertRow(ServiceCategory.EXCURSIONS, Kind.PAID, Kind.PAID, Kind.ORDERABLE);
        assertRow(ServiceCategory.INSURANCE, Kind.INCLUDED, Kind.INCLUDED, Kind.ORDERABLE);
    }

    @Test
    void walletExistsOnlyOnCruiseAndCarRentalOnlyInDynamicPackage() {
        assertRow(ServiceCategory.PASSENGER_WALLET, Kind.NOT_APPLICABLE, Kind.INCLUDED, Kind.NOT_APPLICABLE);
        assertRow(ServiceCategory.CAR_RENTAL, Kind.NOT_APPLICABLE, Kind.NOT_APPLICABLE, Kind.ORDERABLE);
        assertThat(HolidayType.CRUISE.hasPassengerWallet()).isTrue();
        assertThat(HolidayType.ALL_INCLUSIVE.hasPassengerWallet()).isFalse();
        assertThat(HolidayType.DYNAMIC_PACKAGE.hasPassengerWallet()).isFalse();
    }

    @Test
    void everyHolidayTypeHasRuleForEveryCategory() {
        for (HolidayType type : HolidayType.values()) {
            for (ServiceCategory category : ServiceCategory.values()) {
                assertThat(type.ruleFor(category)).as(type + "/" + category).isNotNull();
            }
        }
    }

    @Test
    void onlyDynamicPackageRequiresOrderedService() {
        assertThat(HolidayType.DYNAMIC_PACKAGE.requiresOrderedService()).isTrue();
        assertThat(HolidayType.CRUISE.requiresOrderedService()).isFalse();
        assertThat(HolidayType.ALL_INCLUSIVE.requiresOrderedService()).isFalse();
    }

    @Test
    void dynamicPackageOffersOnlyOrderableCategories() {
        assertThat(HolidayType.DYNAMIC_PACKAGE.availableCategories()).containsExactly(
                ServiceCategory.FLIGHT, ServiceCategory.ACCOMMODATION, ServiceCategory.MEALS,
                ServiceCategory.EXCURSIONS, ServiceCategory.INSURANCE, ServiceCategory.CAR_RENTAL);
    }

    @Test
    void includedRuleAllowsOnlyIncludedCharge() {
        OfferRule rule = OfferRule.included();

        assertThat(rule.allows(ItemCharge.INCLUDED)).isTrue();
        assertThat(rule.allows(ItemCharge.EXTRA)).isFalse();
    }

    @Test
    void paidAndOrderableRulesAllowOnlyExtraCharge() {
        for (OfferRule rule : new OfferRule[] {OfferRule.paid(), OfferRule.orderable()}) {
            assertThat(rule.allows(ItemCharge.EXTRA)).isTrue();
            assertThat(rule.allows(ItemCharge.INCLUDED)).isFalse();
        }
    }

    @Test
    void notApplicableRuleAllowsNothing() {
        OfferRule rule = OfferRule.notApplicable();

        assertThat(rule.isAvailable()).isFalse();
        assertThat(rule.allows(ItemCharge.INCLUDED)).isFalse();
        assertThat(rule.allows(ItemCharge.EXTRA)).isFalse();
    }

    @Test
    void dailyLimitRuleAllowsBothChargesAndCountsLimitPerPersonPerDay() {
        OfferRule snacks = OfferRule.includedPerDay(2);

        assertThat(snacks.allows(ItemCharge.INCLUDED)).isTrue();
        assertThat(snacks.allows(ItemCharge.EXTRA)).isTrue();
        assertThat(snacks.hasIncludedLimit()).isTrue();
        // 8 dni, 2 osoby: 2 × 8 × 2 = 32 przekąski w cenie.
        assertThat(snacks.includedLimit(8, 2)).isEqualTo(32);
        assertThat(snacks.description()).isEqualTo("2 dziennie na osobę w cenie, każda następna płatna");
    }

    @Test
    void includedLimitForOtherRules() {
        assertThat(OfferRule.included().includedLimit(8, 2)).isEqualTo(Integer.MAX_VALUE);
        assertThat(OfferRule.paid().includedLimit(8, 2)).isZero();
        assertThat(OfferRule.orderable().includedLimit(8, 2)).isZero();
        assertThat(OfferRule.notApplicable().includedLimit(8, 2)).isZero();
    }

    @Test
    void descriptionsArePolish() {
        assertThat(OfferRule.included().description()).isEqualTo("W cenie");
        assertThat(OfferRule.paid().description()).isEqualTo("Płatne");
        assertThat(OfferRule.orderable().description()).isEqualTo("Można zamówić");
        assertThat(OfferRule.notApplicable().description()).isEqualTo("Niedostępne");
    }

    @Test
    void rejectsInconsistentRules() {
        assertThatThrownBy(() -> OfferRule.includedPerDay(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OfferRule(Kind.PAID, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OfferRule(null, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}

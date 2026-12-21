package pl.agh.to.biuropodrozy.access;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Prawa dostępu ról, sprawdzane na samych ścieżkach (bez Springa). */
class AccessPolicyTest {

    private final AccessPolicy policy = new AccessPolicy();
    private final CurrentUser agency = CurrentUser.agency();
    private final CurrentUser accounting = CurrentUser.accounting();
    private final CurrentUser lot = new CurrentUser(UserRole.PROVIDER, 7L, "Wykonawca: LOT");

    private boolean allowed(CurrentUser user, String method, String path) {
        return policy.isAllowed(user, method, path);
    }

    @Test
    void everyoneMayUseStartPageSwitcherStylesAndErrorPage() {
        for (CurrentUser user : new CurrentUser[] {agency, accounting, lot}) {
            assertThat(allowed(user, "GET", "/")).isTrue();
            assertThat(allowed(user, "POST", "/session/switch")).isTrue();
            assertThat(allowed(user, "GET", "/css/app.css")).isTrue();
            assertThat(allowed(user, "GET", "/error")).isTrue();
        }
    }

    @Test
    void agencyMayDoEverythingExceptWritingPayments() {
        for (String path : new String[] {"/contracts", "/contracts/new", "/contracts/5/edit", "/agencies", "/people",
                "/services", "/providers", "/providers/7/orders", "/csv", "/csv/export", "/accounting",
                "/accounting/contracts/5"}) {
            assertThat(allowed(agency, "GET", path)).as("GET " + path).isTrue();
        }
        assertThat(allowed(agency, "POST", "/contracts")).isTrue();
        assertThat(allowed(agency, "POST", "/contracts/5/extras")).isTrue();
        assertThat(allowed(agency, "POST", "/csv/import")).isTrue();
        assertThat(allowed(agency, "POST", "/accounting/contracts/5/payments")).isFalse();
        assertThat(allowed(agency, "POST", "/accounting/contracts/5/payments/1/delete")).isFalse();
    }

    @Test
    void accountingSeesContractsReadOnlyAndWorksInAccounting() {
        assertThat(allowed(accounting, "GET", "/contracts")).isTrue();
        assertThat(allowed(accounting, "GET", "/contracts/12")).isTrue();
        assertThat(allowed(accounting, "GET", "/accounting")).isTrue();
        assertThat(allowed(accounting, "GET", "/accounting/contracts/12")).isTrue();
        assertThat(allowed(accounting, "POST", "/accounting/contracts/12/payments")).isTrue();
        assertThat(allowed(accounting, "POST", "/accounting/contracts/12/payments/3/delete")).isTrue();
    }

    @Test
    void accountingCannotChangeOrSeeAnythingElse() {
        assertThat(allowed(accounting, "GET", "/contracts/new")).isFalse();
        assertThat(allowed(accounting, "GET", "/contracts/12/edit")).isFalse();
        assertThat(allowed(accounting, "POST", "/contracts")).isFalse();
        assertThat(allowed(accounting, "POST", "/contracts/12")).isFalse();
        assertThat(allowed(accounting, "POST", "/contracts/12/delete")).isFalse();
        assertThat(allowed(accounting, "POST", "/contracts/12/extras")).isFalse();
        assertThat(allowed(accounting, "POST", "/contracts/12/items/4/delete")).isFalse();
        for (String path : new String[] {"/agencies", "/people", "/services", "/providers", "/providers/7/orders",
                "/csv", "/csv/export"}) {
            assertThat(allowed(accounting, "GET", path)).as("GET " + path).isFalse();
        }
        assertThat(allowed(accounting, "POST", "/csv/import")).isFalse();
    }

    @Test
    void providerSeesOnlyItsOwnOrders() {
        assertThat(allowed(lot, "GET", "/providers/7/orders")).isTrue();
        assertThat(allowed(lot, "GET", "/providers/7/orders/")).isTrue();
        assertThat(allowed(lot, "GET", "/providers/8/orders")).isFalse();
        assertThat(allowed(lot, "GET", "/providers/70/orders")).isFalse();
        assertThat(allowed(lot, "GET", "/providers")).isFalse();
        assertThat(allowed(lot, "GET", "/providers/7/edit")).isFalse();
        assertThat(allowed(lot, "POST", "/providers/7/orders")).isFalse();
        assertThat(allowed(lot, "POST", "/providers/7/delete")).isFalse();
    }

    @Test
    void providerCannotSeeContractsPricesOrMoney() {
        for (String path : new String[] {"/contracts", "/contracts/5", "/accounting", "/accounting/contracts/5",
                "/services", "/people", "/agencies", "/csv", "/csv/export"}) {
            assertThat(allowed(lot, "GET", path)).as("GET " + path).isFalse();
        }
    }

    @Test
    void headIsTreatedLikeGet() {
        assertThat(allowed(accounting, "HEAD", "/contracts/5")).isTrue();
        assertThat(allowed(lot, "HEAD", "/providers/7/orders")).isTrue();
        assertThat(allowed(lot, "HEAD", "/contracts")).isFalse();
    }

    @Test
    void denialMessageExplainsWhatTheRoleMayDo() {
        assertThat(policy.denialMessage(agency)).contains("księgowość");
        assertThat(policy.denialMessage(accounting)).contains("tylko do odczytu");
        assertThat(policy.denialMessage(lot)).contains("własnych usług");
    }
}

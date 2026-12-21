package pl.agh.to.biuropodrozy.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/** Użytkownik wybrany przełącznikiem (bez Springa i bazy). */
class CurrentUserTest {

    @Test
    void agencyAndAccountingHaveNoProvider() {
        assertThat(CurrentUser.agency().role()).isEqualTo(UserRole.AGENCY);
        assertThat(CurrentUser.agency().providerId()).isNull();
        assertThat(CurrentUser.agency().value()).isEqualTo("AGENCY");
        assertThat(CurrentUser.accounting().value()).isEqualTo("ACCOUNTING");
        assertThat(CurrentUser.accounting().label()).isEqualTo("Księgowość");
    }

    @Test
    void providerUserKnowsItsProvider() {
        ServiceProvider lot = new ServiceProvider("LOT", ProviderType.AIRLINE);
        // Identyfikator nadaje baza; bez bazy wykonawca nie ma jeszcze id.
        assertThatThrownBy(() -> CurrentUser.provider(lot)).isInstanceOf(IllegalArgumentException.class);

        CurrentUser user = new CurrentUser(UserRole.PROVIDER, 7L, "Wykonawca: LOT");

        assertThat(user.isProvider()).isTrue();
        assertThat(user.value()).isEqualTo("PROVIDER:7");
        assertThat(user.providerId()).isEqualTo(7L);
    }

    @Test
    void onlyProviderRoleMayHaveProviderId() {
        assertThatThrownBy(() -> new CurrentUser(UserRole.AGENCY, 7L, "Biuro"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CurrentUser(UserRole.PROVIDER, null, "Wykonawca"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void roleFlagsMatchRole() {
        assertThat(CurrentUser.agency().isAgency()).isTrue();
        assertThat(CurrentUser.agency().isAccounting()).isFalse();
        assertThat(CurrentUser.accounting().isAccounting()).isTrue();
        assertThat(CurrentUser.accounting().isProvider()).isFalse();
    }

    @Test
    void withoutSessionUserIsAgency() {
        assertThat(CurrentUser.from(null)).isEqualTo(CurrentUser.agency());
    }

    @Test
    void roleNamesArePolish() {
        assertThat(UserRole.AGENCY.displayName()).isEqualTo("Biuro podróży");
        assertThat(UserRole.PROVIDER.displayName()).isEqualTo("Wykonawca");
    }
}

package pl.agh.to.biuropodrozy.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ServiceProviderTest {

    @Test
    void createsProviderWithStrippedNameAndType() {
        ServiceProvider provider = new ServiceProvider("  LOT Polish Airlines ", ProviderType.AIRLINE);

        assertThat(provider.getName()).isEqualTo("LOT Polish Airlines");
        assertThat(provider.getType()).isEqualTo(ProviderType.AIRLINE);
    }

    @Test
    void rejectsBlankNameAndMissingType() {
        assertThatThrownBy(() -> new ServiceProvider("  ", ProviderType.SPA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nazwa wykonawcy");
        assertThatThrownBy(() -> new ServiceProvider("Hotel Neptun", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Rodzaj wykonawcy");
        assertThatThrownBy(() -> new ServiceProvider("x".repeat(151), ProviderType.SPA))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("najwyżej 150 znaków");
    }

    @Test
    void renameAndChangeTypeKeepPreviousValuesWhenNewOnesAreInvalid() {
        ServiceProvider provider = new ServiceProvider("Hotel Neptun", ProviderType.HOTEL_OR_SHIP);

        assertThatThrownBy(() -> provider.rename(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> provider.changeType(null)).isInstanceOf(IllegalArgumentException.class);

        assertThat(provider.getName()).isEqualTo("Hotel Neptun");
        assertThat(provider.getType()).isEqualTo(ProviderType.HOTEL_OR_SHIP);

        provider.rename("Hotel Posejdon");
        provider.changeType(ProviderType.SHIP);
        assertThat(provider.getName()).isEqualTo("Hotel Posejdon");
        assertThat(provider.getType()).isEqualTo(ProviderType.SHIP);
    }

    @Test
    void externalCompaniesAreAirlinesInsurersCarRentalsAndLocalTourOperators() {
        Set<ProviderType> external = EnumSet.of(ProviderType.AIRLINE, ProviderType.INSURER,
                ProviderType.CAR_RENTAL, ProviderType.LOCAL_TOURS);

        for (ProviderType type : ProviderType.values()) {
            assertThat(type.isExternal()).as(type.name()).isEqualTo(external.contains(type));
            assertThat(new ServiceProvider("Firma", type).isExternal()).isEqualTo(external.contains(type));
        }
    }

    @Test
    void everyTypeHasPolishDisplayName() {
        assertThat(Arrays.stream(ProviderType.values()).map(ProviderType::displayName))
                .doesNotContainNull()
                .doesNotHaveDuplicates()
                .contains("Linie lotnicze", "Ubezpieczyciel", "SPA");
    }
}

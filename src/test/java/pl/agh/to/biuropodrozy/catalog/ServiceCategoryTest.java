package pl.agh.to.biuropodrozy.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/** Kategorie usług i klasyfikacja usługi (bez Springa i bazy). */
class ServiceCategoryTest {

    @Test
    void everyCategoryHasNameAndProviderType() {
        for (ServiceCategory category : ServiceCategory.values()) {
            assertThat(category.displayName()).isNotBlank();
            assertThat(category.providerType()).isNotNull();
        }
    }

    @Test
    void categoriesFollowProviderColumnOfOfferTable() {
        assertThat(ServiceCategory.FLIGHT.providerType()).isEqualTo(ProviderType.AIRLINE);
        assertThat(ServiceCategory.MEALS.providerType()).isEqualTo(ProviderType.RESTAURANT);
        assertThat(ServiceCategory.SNACKS.providerType()).isEqualTo(ProviderType.RESTAURANT);
        assertThat(ServiceCategory.DRINKS.providerType()).isEqualTo(ProviderType.RESTAURANT);
        assertThat(ServiceCategory.FITNESS.providerType()).isEqualTo(ProviderType.SPA);
        assertThat(ServiceCategory.MASSAGE.providerType()).isEqualTo(ProviderType.SPA);
        assertThat(ServiceCategory.POOL_BEACH.providerType()).isEqualTo(ProviderType.HOTEL_OR_SHIP);
        assertThat(ServiceCategory.EXCURSIONS.providerType()).isEqualTo(ProviderType.LOCAL_TOURS);
        assertThat(ServiceCategory.INSURANCE.providerType()).isEqualTo(ProviderType.INSURER);
        assertThat(ServiceCategory.CAR_RENTAL.providerType()).isEqualTo(ProviderType.CAR_RENTAL);
    }

    @Test
    void passengerWalletIsNotACatalogServiceCategory() {
        assertThat(ServiceCategory.PASSENGER_WALLET.isServiceCategory()).isFalse();
        assertThat(ServiceCategory.forServices()).hasSize(12).doesNotContain(ServiceCategory.PASSENGER_WALLET);
    }

    @Test
    void serviceWithoutClassificationBehavesAsInM1() {
        TravelService service = new TravelService("Fitness");

        assertThat(service.isClassified()).isFalse();
        assertThat(service.getCategory()).isNull();
        assertThat(service.getProvider()).isNull();
    }

    @Test
    void classifiesServiceWithProviderOfMatchingType() {
        ServiceProvider spa = new ServiceProvider("SPA Relax", ProviderType.SPA);

        TravelService service = new TravelService("Fitness", ServiceCategory.FITNESS, spa);

        assertThat(service.getCategory()).isEqualTo(ServiceCategory.FITNESS);
        assertThat(service.getProvider()).isSameAs(spa);
        assertThat(service.isClassified()).isTrue();
    }

    @Test
    void rejectsProviderOfWrongType() {
        ServiceProvider airline = new ServiceProvider("LOT", ProviderType.AIRLINE);

        assertThatThrownBy(() -> new TravelService("Fitness", ServiceCategory.FITNESS, airline))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SPA")
                .hasMessageContaining("LOT");
    }

    @Test
    void categoryRequiresProviderAndProviderRequiresCategory() {
        ServiceProvider spa = new ServiceProvider("SPA Relax", ProviderType.SPA);

        assertThatThrownBy(() -> new TravelService("Fitness", ServiceCategory.FITNESS, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("musi mieć wykonawcę");
        assertThatThrownBy(() -> new TravelService("Fitness", null, spa))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("z wybraną kategorią");
    }

    @Test
    void walletCannotBeAssignedToCatalogService() {
        ServiceProvider ship = new ServiceProvider("MS Baltyk", ProviderType.SHIP);

        assertThatThrownBy(() -> new TravelService("Portfel", ServiceCategory.PASSENGER_WALLET, ship))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("portfel pasażera");
    }

    @Test
    void failedClassificationKeepsPreviousOne() {
        ServiceProvider spa = new ServiceProvider("SPA Relax", ProviderType.SPA);
        ServiceProvider airline = new ServiceProvider("LOT", ProviderType.AIRLINE);
        TravelService service = new TravelService("Fitness", ServiceCategory.FITNESS, spa);

        assertThatThrownBy(() -> service.classify(ServiceCategory.FITNESS, airline))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(service.getCategory()).isEqualTo(ServiceCategory.FITNESS);
        assertThat(service.getProvider()).isSameAs(spa);
    }

    @Test
    void classificationCanBeCleared() {
        ServiceProvider spa = new ServiceProvider("SPA Relax", ProviderType.SPA);
        TravelService service = new TravelService("Fitness", ServiceCategory.FITNESS, spa);

        service.classify(null, null);

        assertThat(service.isClassified()).isFalse();
        assertThat(service.getProvider()).isNull();
    }
}

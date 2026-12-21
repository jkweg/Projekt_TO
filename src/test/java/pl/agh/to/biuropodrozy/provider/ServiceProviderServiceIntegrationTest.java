package pl.agh.to.biuropodrozy.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/** Zapis wykonawców w bazie; każda operacja serwisu jest zatwierdzana, a odczyt idzie z bazy. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ServiceProviderServiceIntegrationTest {

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private ServiceProviderRepository repository;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    @Test
    void createsAndReadsProviderFromDatabase() {
        Long id = providers.create("  LOT ", ProviderType.AIRLINE).getId();

        ServiceProvider stored = providers.get(id);

        assertThat(stored.getName()).isEqualTo("LOT");
        assertThat(stored.getType()).isEqualTo(ProviderType.AIRLINE);
        assertThat(stored.isExternal()).isTrue();
    }

    @Test
    void listsProvidersSortedByName() {
        providers.create("Zdrowie SPA", ProviderType.SPA);
        providers.create("Allianz", ProviderType.INSURER);

        assertThat(providers.findAll()).extracting(ServiceProvider::getName)
                .containsExactly("Allianz", "Zdrowie SPA");
    }

    @Test
    void nameMustBeUniqueIgnoringCase() {
        providers.create("Allianz", ProviderType.INSURER);

        assertThatThrownBy(() -> providers.create("ALLIANZ", ProviderType.INSURER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Wykonawca o nazwie „ALLIANZ” już istnieje.");
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void updateChangesNameAndTypeTogether() {
        Long id = providers.create("Neptun", ProviderType.HOTEL_OR_SHIP).getId();

        providers.update(id, "Neptun Ship", ProviderType.SHIP);

        ServiceProvider stored = providers.get(id);
        assertThat(stored.getName()).isEqualTo("Neptun Ship");
        assertThat(stored.getType()).isEqualTo(ProviderType.SHIP);
    }

    @Test
    void invalidUpdateLeavesProviderUnchanged() {
        Long id = providers.create("Neptun", ProviderType.HOTEL_OR_SHIP).getId();
        providers.create("Atlantis", ProviderType.HOTEL_OR_SHIP);

        assertThatThrownBy(() -> providers.update(id, "atlantis", ProviderType.SHIP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("już istnieje");
        assertThatThrownBy(() -> providers.update(id, "Nowa nazwa", null))
                .isInstanceOf(IllegalArgumentException.class);

        ServiceProvider stored = providers.get(id);
        assertThat(stored.getName()).isEqualTo("Neptun");
        assertThat(stored.getType()).isEqualTo(ProviderType.HOTEL_OR_SHIP);
    }

    @Test
    void keepingTheSameNameOnUpdateIsNotADuplicate() {
        Long id = providers.create("Neptun", ProviderType.HOTEL_OR_SHIP).getId();

        providers.update(id, "Neptun", ProviderType.SHIP);

        assertThat(providers.get(id).getType()).isEqualTo(ProviderType.SHIP);
    }

    @Test
    void deletesProviderAndReportsMissingOne() {
        Long id = providers.create("Neptun", ProviderType.HOTEL_OR_SHIP).getId();

        providers.delete(id);

        assertThat(repository.existsById(id)).isFalse();
        assertThatThrownBy(() -> providers.get(id)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> providers.delete(999_999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999999");
    }
}

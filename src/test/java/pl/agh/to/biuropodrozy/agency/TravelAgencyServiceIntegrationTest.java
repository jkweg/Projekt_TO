package pl.agh.to.biuropodrozy.agency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Test bez transakcji testowej: każda operacja serwisu jest zatwierdzana,
 * a odczyt odbywa się w nowym kontekście, czyli rzeczywiście z bazy.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class TravelAgencyServiceIntegrationTest {

    @Autowired
    private TravelAgencyService service;

    @Autowired
    private TravelAgencyRepository repository;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @Test
    void createsAndReadsAgencyFromDatabase() {
        Long id = service.create("  Słoneczne Podróże ").getId();

        assertThat(id).isNotNull();
        assertThat(service.get(id).getName()).isEqualTo("Słoneczne Podróże");
        assertThat(service.findAll()).extracting(TravelAgency::getName)
                .containsExactly("Słoneczne Podróże");
    }

    @Test
    void listsAgenciesSortedByName() {
        service.create("Zefir");
        service.create("Atlas");

        assertThat(service.findAll()).extracting(TravelAgency::getName)
                .containsExactly("Atlas", "Zefir");
    }

    @Test
    void renamePersistsNewName() {
        Long id = service.create("Biuro A").getId();

        service.rename(id, "Biuro B");

        assertThat(service.get(id).getName()).isEqualTo("Biuro B");
    }

    @Test
    void rejectsBlankNameAndKeepsDatabaseUnchanged() {
        Long id = service.create("Biuro A").getId();

        assertThatThrownBy(() -> service.create("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.rename(id, ""))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(repository.count()).isEqualTo(1);
        assertThat(service.get(id).getName()).isEqualTo("Biuro A");
    }

    @Test
    void deletesAgency() {
        Long id = service.create("Biuro do usunięcia").getId();

        service.delete(id);

        assertThat(repository.existsById(id)).isFalse();
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void reportsMissingAgency() {
        assertThatThrownBy(() -> service.rename(999_999L, "X"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999999");
        assertThatThrownBy(() -> service.delete(999_999L))
                .isInstanceOf(NotFoundException.class);
    }
}

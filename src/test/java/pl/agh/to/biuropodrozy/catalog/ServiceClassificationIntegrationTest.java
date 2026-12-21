package pl.agh.to.biuropodrozy.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Kategoria i wykonawca usługi zapisane w bazie oraz ich wpływ na usuwanie wykonawców. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ServiceClassificationIntegrationTest {

    @Autowired
    private CatalogService catalog;

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private ContractService contracts;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private Long spaId;
    private Long airlineId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        spaId = providers.create("SPA Relax", ProviderType.SPA).getId();
        airlineId = providers.create("LOT", ProviderType.AIRLINE).getId();
    }

    @Test
    void createsClassifiedServiceAndReadsItBackFromDatabase() {
        Long id = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();

        TravelService stored = catalog.getService(id);

        assertThat(stored.getCategory()).isEqualTo(ServiceCategory.FITNESS);
        assertThat(stored.getProvider().getName()).isEqualTo("SPA Relax");
        assertThat(catalog.findAllServices()).extracting(s -> s.getProvider().getName())
                .containsExactly("SPA Relax");
    }

    @Test
    void serviceCreatedWithoutCategoryStaysUnclassified() {
        Long id = catalog.createService("Wycieczka").getId();

        assertThat(catalog.getService(id).isClassified()).isFalse();
    }

    @Test
    void rejectsProviderOfWrongTypeAndDoesNotSaveService() {
        assertThatThrownBy(() -> catalog.createService("Fitness", ServiceCategory.FITNESS, airlineId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("realizuje wykonawca rodzaju");

        assertThat(catalog.findAllServices()).isEmpty();
    }

    @Test
    void rejectsUnknownProvider() {
        assertThatThrownBy(() -> catalog.createService("Fitness", ServiceCategory.FITNESS, 999_999L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void classifiesAndUnclassifiesExistingService() {
        Long id = catalog.createService("Fitness").getId();

        catalog.classifyService(id, ServiceCategory.FITNESS, spaId);
        assertThat(catalog.getService(id).getCategory()).isEqualTo(ServiceCategory.FITNESS);

        catalog.classifyService(id, null, null);
        assertThat(catalog.getService(id).isClassified()).isFalse();
    }

    @Test
    void renamingKeepsClassification() {
        Long id = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();

        catalog.renameService(id, "Siłownia");

        TravelService stored = catalog.getService(id);
        assertThat(stored.getName()).isEqualTo("Siłownia");
        assertThat(stored.getCategory()).isEqualTo(ServiceCategory.FITNESS);
    }

    @Test
    void providerWithServicesCannotBeDeletedOrChangeType() {
        catalog.createService("Fitness", ServiceCategory.FITNESS, spaId);
        catalog.createService("Joga", ServiceCategory.FITNESS, spaId);

        assertThatThrownBy(() -> providers.delete(spaId))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("Fitness, Joga");
        assertThatThrownBy(() -> providers.update(spaId, "SPA Relax", ProviderType.RESTAURANT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Fitness, Joga");

        assertThat(providers.get(spaId).getType()).isEqualTo(ProviderType.SPA);
        // Zmiana samej nazwy jest dozwolona.
        assertThat(providers.update(spaId, "SPA Relax Plus", ProviderType.SPA).getName()).isEqualTo("SPA Relax Plus");
    }

    @Test
    void providerCanBeDeletedAfterServicesAreMoved() {
        Long fitnessId = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();

        catalog.classifyService(fitnessId, null, null);
        providers.delete(spaId);

        assertThat(providers.findAll()).extracting(p -> p.getName()).containsExactly("LOT");
    }

    @Test
    void categoryOfServiceUsedInContractCannotBeChanged() {
        Long fitnessId = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        Long agencyId = agencies.create("Słoneczne Podróże").getId();
        Long clientId = people.create("Anna", "Kowalska").getId();
        contracts.create(new ContractDraft("U/2027/001", agencyId, clientId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Rodos", new BigDecimal("3000"),
                List.of(), List.of(new ItemLine(fitnessId, 1, ItemCharge.INCLUDED))));

        assertThatThrownBy(() -> catalog.classifyService(fitnessId, ServiceCategory.MASSAGE, spaId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("U/2027/001");
        assertThatThrownBy(() -> catalog.classifyService(fitnessId, null, null))
                .isInstanceOf(IllegalArgumentException.class);

        // Ta sama kategoria z innym wykonawcą jest dozwolona.
        Long otherSpaId = providers.create("Zdrowie SPA", ProviderType.SPA).getId();
        catalog.classifyService(fitnessId, ServiceCategory.FITNESS, otherSpaId);
        assertThat(catalog.getService(fitnessId).getProvider().getName()).isEqualTo("Zdrowie SPA");
    }
}

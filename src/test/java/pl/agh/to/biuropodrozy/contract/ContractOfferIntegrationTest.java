package pl.agh.to.biuropodrozy.contract;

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
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Reguły oferty przy zawieraniu i zmianie umowy: niezgodna umowa nie trafia do bazy. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ContractOfferIntegrationTest {

    private static final LocalDate JULY_10 = LocalDate.of(2027, 7, 10);
    private static final LocalDate JULY_17 = LocalDate.of(2027, 7, 17);

    @Autowired
    private ContractService contracts;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private Long agencyId;
    private Long annaId;
    private Long fitnessId;
    private Long snackId;
    private Long carId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        agencyId = agencies.create("Słoneczne Podróże").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        Long spaId = providers.create("SPA Relax", ProviderType.SPA).getId();
        Long bistroId = providers.create("Bistro", ProviderType.RESTAURANT).getId();
        Long rentId = providers.create("Rent Car", ProviderType.CAR_RENTAL).getId();
        fitnessId = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();
        snackId = catalog.createService("Przekąska", ServiceCategory.SNACKS, bistroId).getId();
        carId = catalog.createService("Wynajem auta", ServiceCategory.CAR_RENTAL, rentId).getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(snackId, new BigDecimal("15"));
        catalog.setPrice(carId, new BigDecimal("300"));
    }

    private ContractDraft draft(String number, HolidayType type, ItemLine... items) {
        return new ContractDraft(number, agencyId, annaId, type, JULY_10, JULY_17, "Gdynia",
                new BigDecimal("2400"), List.of(), List.of(items));
    }

    @Test
    void contractAgainstOfferIsNotSaved() {
        assertThatThrownBy(() -> contracts.create(
                draft("U/1", HolidayType.ALL_INCLUSIVE, new ItemLine(fitnessId, 1, ItemCharge.EXTRA))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zawsze w cenie");

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void dynamicPackageWithoutServicesIsNotSaved() {
        assertThatThrownBy(() -> contracts.create(draft("U/1", HolidayType.DYNAMIC_PACKAGE)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("co najmniej jednej usługi");

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void dynamicPackageWithOrderedServiceIsSaved() {
        TravelContractView saved = new TravelContractView(contracts.create(
                draft("U/1", HolidayType.DYNAMIC_PACKAGE, new ItemLine(carId, 1, ItemCharge.EXTRA))));

        assertThat(saved.total()).isEqualTo(new BigDecimal("2700.00"));
    }

    @Test
    void snackLimitIsEnforcedWhenCreating() {
        assertThatThrownBy(() -> contracts.create(
                draft("U/1", HolidayType.CRUISE, new ItemLine(snackId, 17, ItemCharge.INCLUDED))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit wynosi 16");

        contracts.create(draft("U/2", HolidayType.CRUISE, new ItemLine(snackId, 16, ItemCharge.INCLUDED)));
        assertThat(contracts.findAll()).hasSize(1);
    }

    @Test
    void updateAgainstOfferRollsBackAndKeepsPreviousState() {
        Long id = contracts.create(draft("U/1", HolidayType.CRUISE, new ItemLine(fitnessId, 2, ItemCharge.EXTRA))).getId();

        assertThatThrownBy(() -> contracts.update(id,
                draft("U/1", HolidayType.ALL_INCLUSIVE, new ItemLine(fitnessId, 2, ItemCharge.EXTRA))))
                .isInstanceOf(IllegalArgumentException.class);

        TravelContract stored = contracts.get(id);
        assertThat(stored.getHolidayType()).isEqualTo(HolidayType.CRUISE);
        assertThat(stored.getItems()).hasSize(1);
    }

    @Test
    void changingCompanionsCannotBreakSnackLimit() {
        Long janId = people.create("Jan", "Kowalski").getId();
        Long id = contracts.create(new ContractDraft("U/1", agencyId, annaId, HolidayType.CRUISE, JULY_10, JULY_17,
                "Gdynia", new BigDecimal("2400"), List.of(janId),
                List.of(new ItemLine(snackId, 32, ItemCharge.INCLUDED)))).getId();

        assertThatThrownBy(() -> contracts.update(id,
                draft("U/1", HolidayType.CRUISE, new ItemLine(snackId, 32, ItemCharge.INCLUDED))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit wynosi 16");
        assertThat(contracts.get(id).getCompanions()).hasSize(1);
    }

    /** Pomocnik czytelności: kwota należna zapisanej umowy. */
    private record TravelContractView(TravelContract contract) {
        BigDecimal total() {
            return contract.totalAmount();
        }
    }
}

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
import org.springframework.jdbc.core.JdbcTemplate;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.PersonService;

/** Portfel pasażera zapisany w bazie. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class PassengerWalletIntegrationTest {

    @Autowired
    private ContractService contracts;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private Long agencyId;
    private Long annaId;
    private Long fitnessId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        agencyId = agencies.create("Słoneczne Podróże").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
    }

    private ContractDraft draft(HolidayType type, String wallet, int fitnessQuantity) {
        return new ContractDraft("M2/001", agencyId, annaId, type, LocalDate.of(2027, 7, 10),
                LocalDate.of(2027, 7, 17), "Gdynia", new BigDecimal("2400"),
                wallet == null ? null : new BigDecimal(wallet), List.of(),
                List.of(new ItemLine(fitnessId, fitnessQuantity, ItemCharge.EXTRA)));
    }

    @Test
    void walletIsStoredAndReadBack() {
        Long id = contracts.create(draft(HolidayType.CRUISE, "1000", 30)).getId();

        TravelContract stored = contracts.get(id);

        assertThat(stored.getPassengerWallet()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(stored.extrasAmount()).isEqualTo(new BigDecimal("1500.00"));
        assertThat(stored.surcharge()).isEqualTo(new BigDecimal("500.00"));
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2900.00"));
    }

    @Test
    void walletCanBeChangedInUpdate() {
        Long id = contracts.create(draft(HolidayType.CRUISE, "1000", 30)).getId();

        contracts.update(id, draft(HolidayType.CRUISE, "1500", 30));

        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2400.00"));
    }

    @Test
    void draftWithoutWalletKeepsM1Total() {
        Long id = contracts.create(draft(HolidayType.CRUISE, null, 2)).getId();

        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void walletOutsideCruiseIsNotSaved() {
        assertThatThrownBy(() -> contracts.create(draft(HolidayType.ALL_INCLUSIVE, "1000", 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Portfel pasażera jest dostępny tylko");

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void negativeWalletIsNotSaved() {
        assertThatThrownBy(() -> contracts.create(draft(HolidayType.CRUISE, "-5", 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Portfel pasażera");

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void totalIsStillNotStoredInDatabase() {
        contracts.create(draft(HolidayType.CRUISE, "1000", 2));

        List<String> columns = jdbc.queryForList(
                "select column_name from information_schema.columns where table_name = 'TRAVEL_CONTRACT'",
                String.class);

        assertThat(columns).contains("PASSENGER_WALLET").noneMatch(name -> name.contains("TOTAL"));
    }
}

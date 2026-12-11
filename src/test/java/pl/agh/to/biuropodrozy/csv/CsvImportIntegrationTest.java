package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.person.PersonService;

/**
 * Odtworzenie danych z pliku CSV w bazie. Porównywany jest stan biznesowy (dane, powiązania, kwoty);
 * identyfikatory nadawane przez bazę po imporcie mogą być inne niż w pliku.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class CsvImportIntegrationTest {

    @Autowired
    private CsvImportService importer;

    @Autowired
    private CsvExportService exporter;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private ContractService contracts;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    /**
     * Scenariusz z planu: dwie umowy, wspólna osoba (Anna podpisuje pierwszą i towarzyszy w drugiej),
     * usługa w cenie, usługa płatna, cena zmieniona po zawarciu umowy, osoba bez umowy,
     * a także biuro bez umów i usługa bez ceny.
     */
    private void createScenario() {
        Long agencyId = agencies.create("Biuro \"Pod Żaglami\", Gdańsk").getId();
        agencies.create("Atlas");
        Long annaId = people.create("Anna", "Kowalska").getId();
        Long janId = people.create("Jan", "Kowalski").getId();
        Long piotrId = people.create("Piotr", "Nowak").getId();
        people.create("Łucja", "Żółkiewska");
        Long fitnessId = catalog.createService("Fitness").getId();
        Long tripId = catalog.createService("Wycieczka do Gdańska").getId();
        catalog.createService("Nocleg");
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(tripId, new BigDecimal("150"));

        contracts.create(new ContractDraft("M1/001", agencyId, annaId, HolidayType.CRUISE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Gdynia", new BigDecimal("2400"),
                List.of(janId),
                List.of(new ItemLine(tripId, 1, ItemCharge.INCLUDED), new ItemLine(fitnessId, 2, ItemCharge.EXTRA))));
        catalog.setPrice(fitnessId, new BigDecimal("80"));
        contracts.create(new ContractDraft("M1/002", agencyId, piotrId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Hurghada", new BigDecimal("3000"),
                List.of(annaId, janId),
                List.of(new ItemLine(fitnessId, 1, ItemCharge.EXTRA))));
    }

    /** Stan biznesowy bazy bez technicznych identyfikatorów, w stałej kolejności. */
    private List<String> businessState() {
        List<String> state = new ArrayList<>();
        for (TravelAgency agency : agencies.findAll()) {
            state.add("AGENCY|" + agency.getName());
        }
        for (Person person : people.findAll()) {
            state.add("PERSON|" + person.fullName());
        }
        for (TravelService service : catalog.findAllServices()) {
            String price = catalog.findCurrentPrice(service.getId())
                    .map(PriceListEntry::getUnitPrice).map(BigDecimal::toPlainString).orElse("brak ceny");
            state.add("SERVICE|" + service.getName() + "|" + price);
        }
        for (TravelContract contract : contracts.findAll()) {
            state.add("CONTRACT|" + contract.getNumber() + "|" + contract.getAgency().getName()
                    + "|" + contract.getClient().fullName() + "|" + contract.getHolidayType()
                    + "|" + contract.getPeriod() + "|" + contract.getPlace() + "|" + contract.getBasePrice()
                    + "|companions=" + contract.getCompanions().stream().map(Person::fullName).sorted().toList()
                    + "|items=" + contract.getItems().stream()
                    .map(item -> item.getServiceName() + ":" + item.getAgreedUnitPrice() + "x"
                            + item.getQuantity() + ":" + item.getCharge() + ":" + item.getService().getName())
                    .sorted().collect(Collectors.joining(","))
                    + "|total=" + contract.totalAmount());
        }
        return state;
    }

    @Test
    void exportedDataIsRestoredInEmptyDatabase() {
        createScenario();
        List<String> before = businessState();
        String csv = exporter.exportAll();

        databaseCleaner.clean();
        assertThat(businessState()).isEmpty();
        ImportSummary summary = importer.replaceAllData(csv);

        assertThat(summary).isEqualTo(new ImportSummary(2, 4, 3, 2, 2, 3, 3));
        assertThat(businessState()).containsExactlyElementsOf(before);

        TravelContract first = contracts.findAll().get(0);
        assertThat(first.getNumber()).isEqualTo("M1/001");
        assertThat(first.getItems().get(1).getAgreedUnitPrice()).isEqualTo(new BigDecimal("50.00"));
        assertThat(first.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(catalog.findPriceList()).extracting(PriceListEntry::getUnitPrice)
                .contains(new BigDecimal("80.00"));
        TravelContract second = contracts.findAll().get(1);
        assertThat(second.getCompanions()).extracting(Person::fullName).containsExactly("Anna Kowalska", "Jan Kowalski");
        assertThat(second.totalAmount()).isEqualTo(new BigDecimal("3080.00"));
    }

    @Test
    void importReplacesAllPreviousData() {
        createScenario();
        String csv = exporter.exportAll();
        List<String> expected = businessState();

        databaseCleaner.clean();
        Long oldAgencyId = agencies.create("Stare biuro").getId();
        Long oldPersonId = people.create("Stara", "Osoba").getId();
        contracts.create(new ContractDraft("X/1", oldAgencyId, oldPersonId, HolidayType.DYNAMIC_PACKAGE,
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 2), "Zakopane", new BigDecimal("100"),
                List.of(), List.of()));

        importer.replaceAllData(csv);

        assertThat(businessState()).containsExactlyElementsOf(expected);
        assertThat(businessState()).noneMatch(line -> line.contains("Stare biuro") || line.contains("X/1"));
    }

    @Test
    void importingTheSameFileTwiceGivesTheSameResult() {
        createScenario();
        String csv = exporter.exportAll();

        importer.replaceAllData(csv);
        List<String> afterFirstImport = businessState();
        importer.replaceAllData(csv);

        assertThat(businessState()).containsExactlyElementsOf(afterFirstImport);
        // Kolejny eksport opisuje ten sam stan (różnią się tylko identyfikatory nadane przez bazę).
        importer.replaceAllData(exporter.exportAll());
        assertThat(businessState()).containsExactlyElementsOf(afterFirstImport);
    }

    @Test
    void invalidFileLeavesPreviousDataUnchanged() {
        createScenario();
        List<String> before = businessState();
        // Poprawny plik z jednym błędnym rekordem na końcu: pozycja z ilością 0.
        TravelContract contract = contracts.findAll().get(0);
        Long fitnessId = catalog.findAllServices().stream()
                .filter(service -> service.getName().equals("Fitness")).findFirst().orElseThrow().getId();
        String invalidItem = String.join(",", CsvLayout.row(CsvLayout.RecordType.ITEM)
                .set(CsvLayout.Column.ID, 999)
                .set(CsvLayout.Column.CONTRACT_ID, contract.getId())
                .set(CsvLayout.Column.SERVICE_ID, fitnessId)
                .set(CsvLayout.Column.SERVICE_NAME, "Fitness")
                .set(CsvLayout.Column.AGREED_UNIT_PRICE, "50.00")
                .set(CsvLayout.Column.QUANTITY, 0)
                .set(CsvLayout.Column.CHARGE, "INCLUDED")
                .values());
        String csv = exporter.exportAll() + invalidItem + "\r\n";

        assertThatThrownBy(() -> importer.replaceAllData(csv))
                .isInstanceOf(CsvImportException.class)
                .hasMessageContaining("(ITEM): Ilość musi być liczbą całkowitą od 1 do 9999.");

        assertThat(businessState()).containsExactlyElementsOf(before);
    }

    @Test
    void fileWithWrongHeaderLeavesPreviousDataUnchanged() {
        createScenario();
        List<String> before = businessState();

        assertThatThrownBy(() -> importer.replaceAllData("id;nazwa\r\n1;Biuro\r\n"))
                .isInstanceOf(CsvImportException.class);

        assertThat(businessState()).containsExactlyElementsOf(before);
    }

    @Test
    void previewReportsCountsWithoutChangingDatabase() {
        createScenario();
        String csv = exporter.exportAll();
        databaseCleaner.clean();
        Long agencyId = agencies.create("Jedyne biuro").getId();

        ImportSummary summary = importer.preview(csv);

        assertThat(summary.contracts()).isEqualTo(2);
        assertThat(summary.describe()).contains("umowy: 2");
        assertThat(agencies.findAll()).extracting(TravelAgency::getId).containsExactly(agencyId);
    }

    @Test
    void fileWithOnlyHeaderIsRejectedBecauseItWouldDeleteAllData() {
        createScenario();
        List<String> before = businessState();
        String headerOnly = CsvLayout.BOM + String.join(",", CsvLayout.HEADER) + "\r\n";

        assertThatThrownBy(() -> importer.preview(headerOnly))
                .isInstanceOf(CsvImportException.class)
                .hasMessageContaining("Plik nie zawiera żadnych rekordów");
        assertThatThrownBy(() -> importer.replaceAllData(headerOnly))
                .isInstanceOf(CsvImportException.class)
                .hasMessageContaining("Plik nie zawiera żadnych rekordów");

        assertThat(businessState()).containsExactlyElementsOf(before);
    }
}

package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/**
 * Eksport i import danych z m2: wykonawcy, kategorie usług, portfel pasażera i wpłaty.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class CsvM2IntegrationTest {

    @Autowired
    private CsvExportService exporter;

    @Autowired
    private CsvImportService importer;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private ServiceProviderService providers;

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

    /** Rejs z portfelem i zamówieniami, dynamiczny pakiet z lotem oraz wpłaty na obu umowach. */
    private void createScenario() {
        Long agencyId = agencies.create("Słoneczne Podróże").getId();
        Long annaId = people.create("Anna", "Kowalska").getId();
        Long piotrId = people.create("Piotr", "Nowak").getId();
        Long airlineId = providers.create("LOT", ProviderType.AIRLINE).getId();
        Long spaId = providers.create("SPA Relax", ProviderType.SPA).getId();
        Long shipId = providers.create("MS Bałtyk", ProviderType.HOTEL_OR_SHIP).getId();

        Long cabinId = catalog.createService("Kabina dwuosobowa", ServiceCategory.ACCOMMODATION, shipId).getId();
        Long fitnessId = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();
        Long massageId = catalog.createService("Masaż relaksacyjny", ServiceCategory.MASSAGE, spaId).getId();
        Long flightId = catalog.createService("Lot Warszawa - Hurghada", ServiceCategory.FLIGHT, airlineId).getId();
        catalog.setPrice(cabinId, new BigDecimal("100"));
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(massageId, new BigDecimal("200"));
        catalog.setPrice(flightId, new BigDecimal("600"));

        Long cruiseId = contracts.create(new ContractDraft("M2/001", agencyId, annaId, HolidayType.CRUISE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Gdynia", new BigDecimal("2400"),
                new BigDecimal("1000"), List.of(),
                List.of(new ItemLine(cabinId, 1, ItemCharge.INCLUDED), new ItemLine(fitnessId, 2, ItemCharge.EXTRA),
                        new ItemLine(massageId, 3, ItemCharge.EXTRA)))).getId();
        Long dynamicId = contracts.create(new ContractDraft("M2/002", agencyId, piotrId,
                HolidayType.DYNAMIC_PACKAGE, LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Hurghada",
                new BigDecimal("500"), BigDecimal.ZERO, List.of(),
                List.of(new ItemLine(flightId, 2, ItemCharge.EXTRA)))).getId();
        contracts.recordPayment(cruiseId, new BigDecimal("1000"), LocalDate.of(2027, 5, 1), "Zaliczka");
        contracts.recordPayment(cruiseId, new BigDecimal("1500"), LocalDate.of(2027, 6, 1), null);
        contracts.recordPayment(dynamicId, new BigDecimal("300.50"), LocalDate.of(2027, 6, 15), "Przelew, \"zaliczka\"");
    }

    /** Stan biznesowy bazy bez technicznych identyfikatorów, w stałej kolejności. */
    private List<String> businessState() {
        List<String> state = new ArrayList<>();
        for (ServiceProvider provider : providers.findAll()) {
            state.add("PROVIDER|" + provider.getName() + "|" + provider.getType());
        }
        for (TravelService service : catalog.findAllServices()) {
            state.add("SERVICE|" + service.getName() + "|" + service.getCategory() + "|"
                    + (service.getProvider() == null ? "-" : service.getProvider().getName()));
        }
        for (TravelContract contract : contracts.findAll()) {
            state.add("CONTRACT|" + contract.getNumber() + "|wallet=" + contract.getPassengerWallet()
                    + "|surcharge=" + contract.surcharge() + "|total=" + contract.totalAmount()
                    + "|paid=" + contract.totalPaid() + "|balance=" + contract.balance()
                    + "|payments=" + contract.getPayments().stream()
                    .map(payment -> payment.getAmount() + "@" + payment.getPaidOn() + ":" + payment.getDescription())
                    .sorted().collect(Collectors.joining(";"))
                    + "|items=" + contract.getItems().stream()
                    .map(item -> item.getServiceName() + "x" + item.getQuantity() + ":" + item.getCharge())
                    .sorted().collect(Collectors.joining(",")));
        }
        return state;
    }

    private static List<CSVRecord> parse(String csv) throws IOException {
        CSVFormat readFormat = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
        return readFormat.parse(new StringReader(csv.substring(1))).getRecords();
    }

    private static List<CSVRecord> ofType(List<CSVRecord> records, String type) {
        return records.stream().filter(record -> record.get("record_type").equals(type)).toList();
    }

    @Test
    void exportContainsProvidersCategoriesWalletAndPayments() throws IOException {
        createScenario();

        List<CSVRecord> records = parse(exporter.exportAll());

        assertThat(ofType(records, "PROVIDER")).extracting(record -> record.get("name"), record -> record.get("provider_type"))
                .containsExactlyInAnyOrder(
                        org.assertj.core.api.Assertions.tuple("LOT", "AIRLINE"),
                        org.assertj.core.api.Assertions.tuple("SPA Relax", "SPA"),
                        org.assertj.core.api.Assertions.tuple("MS Bałtyk", "HOTEL_OR_SHIP"));
        assertThat(ofType(records, "SERVICE")).allSatisfy(record -> {
            assertThat(record.get("category")).isNotBlank();
            assertThat(record.get("provider_id")).isNotBlank();
        });
        assertThat(ofType(records, "CONTRACT")).extracting(record -> record.get("contract_number"),
                        record -> new BigDecimal(record.get("passenger_wallet")))
                .containsExactlyInAnyOrder(
                        org.assertj.core.api.Assertions.tuple("M2/001", new BigDecimal("1000.00")),
                        org.assertj.core.api.Assertions.tuple("M2/002", new BigDecimal("0.00")));
        List<CSVRecord> payments = ofType(records, "PAYMENT");
        assertThat(payments).hasSize(3);
        assertThat(payments).extracting(record -> record.get("description"))
                .containsExactlyInAnyOrder("Zaliczka", "", "Przelew, \"zaliczka\"");
        assertThat(payments).extracting(record -> record.get("paid_on"))
                .containsExactlyInAnyOrder("2027-05-01", "2027-06-01", "2027-06-15");
    }

    @Test
    void exportedM2DataIsRestoredWithProvidersWalletAndPayments() {
        createScenario();
        List<String> before = businessState();
        String csv = exporter.exportAll();

        databaseCleaner.clean();
        assertThat(businessState()).isEmpty();
        ImportSummary summary = importer.replaceAllData(csv);

        assertThat(summary.providers()).isEqualTo(3);
        assertThat(summary.payments()).isEqualTo(3);
        assertThat(summary.describe()).contains("wykonawcy: 3").contains("wpłaty: 3");
        assertThat(businessState()).containsExactlyElementsOf(before);
        TravelContract cruise = contracts.findAll().get(0);
        assertThat(cruise.getPassengerWallet()).isEqualByComparingTo("1000");
        assertThat(cruise.surcharge()).isEqualByComparingTo("0");
        assertThat(cruise.balance()).isEqualByComparingTo(cruise.totalAmount().subtract(new BigDecimal("2500")));
    }

    @Test
    void importReplacesProvidersAndKeepsOldDataWhenFileIsInvalid() {
        createScenario();
        List<String> before = businessState();
        String csv = exporter.exportAll();
        String broken = csv.replace("2027-06-15", "15.06.2027");

        assertThatThrownBy(() -> importer.replaceAllData(broken)).isInstanceOf(CsvImportException.class);

        assertThat(businessState()).containsExactlyElementsOf(before);
        assertThat(providers.findAll()).hasSize(3);
    }

    @Test
    void walletOnNonCruiseContractIsRejectedByImport() {
        createScenario();
        String csv = exporter.exportAll();
        String invalid = csv.replace(",CRUISE,", ",ALL_INCLUSIVE,");

        assertThatThrownBy(() -> importer.preview(invalid))
                .isInstanceOf(CsvImportException.class)
                .hasMessageContaining("Portfel pasażera");
    }
}

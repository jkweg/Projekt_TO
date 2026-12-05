package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.person.PersonService;

@SpringBootTest
@Import(DatabaseCleaner.class)
class CsvExportIntegrationTest {

    private static final String AGENCY_WITH_QUOTES = "Biuro \"Pod Żaglami\", Gdańsk";
    private static final String PLACE_WITH_NEW_LINE = "Gdynia, nabrzeże \"Francuskie\"\nterminal 2";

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

    private Long agencyId;
    private Long unusedAgencyId;
    private Long annaId;
    private Long janId;
    private Long lonelyPersonId;
    private Long fitnessId;
    private Long tripId;
    private Long unpricedServiceId;
    private Long contractId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    private void createSampleData() {
        agencyId = agencies.create(AGENCY_WITH_QUOTES).getId();
        unusedAgencyId = agencies.create("Atlas; Kraków").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        janId = people.create("Jan", "Kowalski").getId();
        lonelyPersonId = people.create("Łucja", "Źdźbło-Żółkiewska").getId();
        fitnessId = catalog.createService("Fitness").getId();
        tripId = catalog.createService("Wycieczka do Gdańska").getId();
        unpricedServiceId = catalog.createService("Nocleg, \"pokój\" 2-os.").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(tripId, new BigDecimal("150"));
        contractId = contracts.create(new ContractDraft("M1/001", agencyId, annaId, HolidayType.CRUISE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), PLACE_WITH_NEW_LINE, new BigDecimal("2400"),
                List.of(janId),
                List.of(new ItemLine(tripId, 1, ItemCharge.INCLUDED), new ItemLine(fitnessId, 2, ItemCharge.EXTRA))))
                .getId();
        // Podwyżka po zawarciu umowy: w pliku cena bieżąca 80, a uzgodniona w umowie 50.
        catalog.setPrice(fitnessId, new BigDecimal("80"));
    }

    private static List<CSVRecord> parse(String csv) throws IOException {
        assertThat(csv.charAt(0)).isEqualTo(CsvLayout.BOM);
        CSVFormat readFormat = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
        return readFormat.parse(new StringReader(csv.substring(1))).getRecords();
    }

    private static List<CSVRecord> ofType(List<CSVRecord> records, String type) {
        return records.stream().filter(record -> record.get("record_type").equals(type)).toList();
    }

    private static Map<String, CSVRecord> byId(List<CSVRecord> records) {
        return records.stream().collect(Collectors.toMap(record -> record.get("id"), Function.identity()));
    }

    @Test
    void emptyDatabaseExportsOnlyBomAndHeader() {
        String csv = exporter.exportAll();

        assertThat(csv).isEqualTo(CsvLayout.BOM + String.join(",", CsvLayout.HEADER) + "\r\n");
    }

    @Test
    void exportContainsAllRecordTypesIncludingRecordsWithoutContracts() throws IOException {
        createSampleData();

        List<CSVRecord> records = parse(exporter.exportAll());

        assertThat(records).extracting(record -> record.get("record_type")).containsExactly(
                "AGENCY", "AGENCY", "PERSON", "PERSON", "PERSON", "SERVICE", "SERVICE", "SERVICE",
                "PRICE", "PRICE", "CONTRACT", "COMPANION", "ITEM", "ITEM");
        assertThat(byId(ofType(records, "AGENCY"))).containsKey(unusedAgencyId.toString());
        assertThat(byId(ofType(records, "PERSON")).get(lonelyPersonId.toString()).get("last_name"))
                .isEqualTo("Źdźbło-Żółkiewska");
        assertThat(byId(ofType(records, "SERVICE"))).containsKey(unpricedServiceId.toString());
        assertThat(ofType(records, "PRICE")).extracting(record -> record.get("service_id"))
                .doesNotContain(unpricedServiceId.toString());
    }

    @Test
    void quotesSeparatorsNewLinesAndPolishCharactersSurviveExport() throws IOException {
        createSampleData();

        String csv = exporter.exportAll();
        List<CSVRecord> records = parse(csv);

        // Cudzysłów w polu jest podwajany, a całe pole ujęte w cudzysłowy (RFC 4180).
        assertThat(csv).contains("\"Biuro \"\"Pod Żaglami\"\", Gdańsk\"");
        assertThat(byId(ofType(records, "AGENCY")).get(agencyId.toString()).get("name")).isEqualTo(AGENCY_WITH_QUOTES);
        assertThat(byId(ofType(records, "AGENCY")).get(unusedAgencyId.toString()).get("name")).isEqualTo("Atlas; Kraków");
        assertThat(byId(ofType(records, "SERVICE")).get(unpricedServiceId.toString()).get("name"))
                .isEqualTo("Nocleg, \"pokój\" 2-os.");
        assertThat(ofType(records, "CONTRACT").get(0).get("place")).isEqualTo(PLACE_WITH_NEW_LINE);
    }

    @Test
    void contractRecordsKeepRelationsAndHistoricalPricesSeparateFromCurrentPriceList() throws IOException {
        createSampleData();

        List<CSVRecord> records = parse(exporter.exportAll());

        CSVRecord contract = ofType(records, "CONTRACT").get(0);
        assertThat(contract.get("id")).isEqualTo(contractId.toString());
        assertThat(contract.get("contract_number")).isEqualTo("M1/001");
        assertThat(contract.get("agency_id")).isEqualTo(agencyId.toString());
        assertThat(contract.get("client_id")).isEqualTo(annaId.toString());
        assertThat(contract.get("holiday_type")).isEqualTo("CRUISE");
        assertThat(contract.get("start_date")).isEqualTo("2027-07-10");
        assertThat(contract.get("end_date")).isEqualTo("2027-07-17");
        assertThat(contract.get("base_price")).isEqualTo("2400.00");
        assertThat(contract.get("name")).isEmpty();

        CSVRecord companion = ofType(records, "COMPANION").get(0);
        assertThat(companion.get("contract_id")).isEqualTo(contractId.toString());
        assertThat(companion.get("person_id")).isEqualTo(janId.toString());

        Map<String, CSVRecord> pricesByService = ofType(records, "PRICE").stream()
                .collect(Collectors.toMap(record -> record.get("service_id"), Function.identity()));
        assertThat(pricesByService.get(fitnessId.toString()).get("unit_price")).isEqualTo("80.00");

        List<CSVRecord> items = ofType(records, "ITEM");
        assertThat(items).extracting(
                        record -> record.get("contract_id"), record -> record.get("service_id"),
                        record -> record.get("service_name"), record -> record.get("agreed_unit_price"),
                        record -> record.get("quantity"), record -> record.get("charge"))
                .containsExactly(
                        tuple(contractId.toString(), tripId.toString(),
                                "Wycieczka do Gdańska", "150.00", "1", "INCLUDED"),
                        tuple(contractId.toString(), fitnessId.toString(),
                                "Fitness", "50.00", "2", "EXTRA"));
        assertThat(items).allSatisfy(item -> assertThat(item.get("unit_price")).isEmpty());
    }
}

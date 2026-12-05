package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.person.PersonService;

/** Pobieranie i przesyłanie pliku CSV w przeglądarce, w tym polskie znaki w UTF-8. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class CsvControllerTest {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private ContractService contracts;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private void createDataWithPolishCharacters() {
        Long agencyId = agencies.create("Biuro „Żagiel”, Gdańsk").getId();
        Long clientId = people.create("Łucja", "Żółkiewska").getId();
        Long companionId = people.create("Jerzy", "Wąsowicz").getId();
        Long serviceId = catalog.createService("Wycieczka do Łeby").getId();
        catalog.setPrice(serviceId, new BigDecimal("150"));
        contracts.create(new ContractDraft("M1/ŁEB/1", agencyId, clientId, HolidayType.DYNAMIC_PACKAGE,
                LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 5), "Łeba", new BigDecimal("1800"),
                List.of(companionId), List.of(new ItemLine(serviceId, 2, ItemCharge.EXTRA))));
    }

    private byte[] downloadExport() throws Exception {
        MvcResult result = mvc.perform(get("/csv/export"))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsByteArray();
    }

    private static MockMultipartFile csvFile(byte[] content) {
        return new MockMultipartFile("file", "dane.csv", "text/csv", content);
    }

    @Test
    void exportIsDownloadedAsUtf8CsvWithBomAndPolishCharacters() throws Exception {
        createDataWithPolishCharacters();

        MvcResult result = mvc.perform(get("/csv/export"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString(".csv")))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(bytes).startsWith(UTF8_BOM);
        String text = new String(bytes, StandardCharsets.UTF_8);
        assertThat(text).contains("\"Biuro „Żagiel”, Gdańsk\"", "Łucja", "Żółkiewska", "Wąsowicz",
                "Wycieczka do Łeby", "M1/ŁEB/1", "Łeba");
    }

    @Test
    void uploadedFileIsPreviewedWithoutChangingDatabase() throws Exception {
        createDataWithPolishCharacters();
        byte[] exported = downloadExport();
        databaseCleaner.clean();
        agencies.create("Biuro, które zostanie zastąpione");

        mvc.perform(multipart("/csv/import").file(csvFile(exported)))
                .andExpect(status().isOk())
                .andExpect(view().name("csv/preview"))
                .andExpect(model().attribute("summary", new ImportSummary(1, 2, 1, 1, 1, 1, 1)))
                .andExpect(content().string(containsString("Zastąp wszystkie dane")))
                .andExpect(content().string(containsString("Żółkiewska")));

        assertThat(agencies.findAll()).extracting(TravelAgency::getName)
                .containsExactly("Biuro, które zostanie zastąpione");
    }

    @Test
    void confirmedImportReplacesDataAndKeepsPolishCharacters() throws Exception {
        createDataWithPolishCharacters();
        String exported = new String(downloadExport(), StandardCharsets.UTF_8);
        databaseCleaner.clean();
        agencies.create("Biuro, które zostanie zastąpione");

        mvc.perform(post("/csv/import/confirm").param("content", exported))
                .andExpect(redirectedUrl("/contracts"));

        assertThat(agencies.findAll()).extracting(TravelAgency::getName)
                .containsExactly("Biuro „Żagiel”, Gdańsk");
        assertThat(people.findAll()).extracting(Person::fullName)
                .containsExactly("Jerzy Wąsowicz", "Łucja Żółkiewska");
        TravelContract contract = contracts.findAll().get(0);
        assertThat(contract.getNumber()).isEqualTo("M1/ŁEB/1");
        assertThat(contract.getPlace()).isEqualTo("Łeba");
        assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2100.00"));
    }

    @Test
    void fileWithOnlyHeaderIsBlockedAndDatabaseStaysUnchanged() throws Exception {
        agencies.create("Atlas");
        byte[] headerOnly = (CsvLayout.BOM + String.join(",", CsvLayout.HEADER) + "\r\n")
                .getBytes(StandardCharsets.UTF_8);

        mvc.perform(multipart("/csv/import").file(csvFile(headerOnly)))
                .andExpect(status().isOk())
                .andExpect(view().name("csv/index"))
                .andExpect(model().attribute("importErrors", List.of(CsvImportService.EMPTY_FILE_MESSAGE)));

        mvc.perform(post("/csv/import/confirm").param("content", new String(headerOnly, StandardCharsets.UTF_8)))
                .andExpect(view().name("csv/index"))
                .andExpect(content().string(containsString("Plik nie zawiera żadnych rekordów")));

        assertThat(agencies.findAll()).hasSize(1);
    }

    @Test
    void fileInOtherEncodingIsRejectedWithHint() throws Exception {
        String content = String.join(",", CsvLayout.HEADER) + "\r\nAGENCY,1,Biuro Żagiel"
                + ",".repeat(CsvLayout.HEADER.length - 3) + "\r\n";

        mvc.perform(multipart("/csv/import").file(csvFile(content.getBytes(Charset.forName("windows-1250")))))
                .andExpect(view().name("csv/index"))
                .andExpect(content().string(containsString("Plik nie jest zapisany w kodowaniu UTF-8.")));

        assertThat(agencies.findAll()).isEmpty();
    }

    @Test
    void invalidRecordsAreListedWithLineNumbers() throws Exception {
        String content = String.join(",", CsvLayout.HEADER) + "\r\nPERSON,1,,Łucja"
                + ",".repeat(CsvLayout.HEADER.length - 4) + "\r\n";

        mvc.perform(multipart("/csv/import").file(csvFile(content.getBytes(StandardCharsets.UTF_8))))
                .andExpect(view().name("csv/index"))
                .andExpect(content().string(containsString("Nie zaimportowano pliku.")))
                .andExpect(content().string(containsString("Wiersz 2 (PERSON)")));

        assertThat(people.findAll()).isEmpty();
    }

    @Test
    void missingFileIsReported() throws Exception {
        mvc.perform(multipart("/csv/import").file(csvFile(new byte[0])))
                .andExpect(view().name("csv/index"))
                .andExpect(content().string(containsString("Wybierz plik CSV do importu.")));
    }
}

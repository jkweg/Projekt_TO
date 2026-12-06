package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.PersonService;

@SpringBootTest
@Import(DatabaseCleaner.class)
class ContractControllerTest {

    private static final String NBSP = " ";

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
    private Long agencyId;
    private Long annaId;
    private Long janId;
    private Long tripId;
    private Long fitnessId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        agencyId = agencies.create("Biuro Żagiel").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        janId = people.create("Jan", "Kowalski").getId();
        tripId = catalog.createService("Wycieczka do Gdańska").getId();
        fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(tripId, new BigDecimal("150"));
        catalog.setPrice(fitnessId, new BigDecimal("50"));
    }

    /** Rejs z planu: cena bazowa 2400 zł, wycieczka w cenie, 2 × fitness po 50 zł, razem 2500 zł. */
    private TravelContract createCruise() {
        return contracts.create(new ContractDraft("M1/001", agencyId, annaId, HolidayType.CRUISE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Gdynia", new BigDecimal("2400"),
                List.of(janId),
                List.of(new ItemLine(tripId, 1, ItemCharge.INCLUDED), new ItemLine(fitnessId, 2, ItemCharge.EXTRA))));
    }

    /**
     * Formularz rejsu w postaci wysyłanej przez przeglądarkę (wiersze usług: fitness, wycieczka).
     * Pary {@code changes} (nazwa pola, wartość) zastępują domyślne wartości pól.
     */
    private MockHttpServletRequestBuilder cruiseForm(String url, String... changes) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("number", "M1/001");
        fields.put("agencyId", agencyId.toString());
        fields.put("clientId", annaId.toString());
        fields.put("holidayType", "CRUISE");
        fields.put("startDate", "2027-07-10");
        fields.put("endDate", "2027-07-17");
        fields.put("place", "Gdynia");
        fields.put("basePrice", "2400");
        fields.put("_companionIds", "on");
        fields.put("items[0].serviceId", fitnessId.toString());
        fields.put("items[0].includedQuantity", "");
        fields.put("items[0].extraQuantity", "2");
        fields.put("items[1].serviceId", tripId.toString());
        fields.put("items[1].includedQuantity", "1");
        fields.put("items[1].extraQuantity", "");
        for (int i = 0; i < changes.length; i += 2) {
            fields.put(changes[i], changes[i + 1]);
        }
        MockHttpServletRequestBuilder request = post(url).param("companionIds", janId.toString());
        fields.forEach(request::param);
        return request;
    }

    @Test
    void listShowsContractSummaryRow() throws Exception {
        createCruise();

        mvc.perform(get("/contracts"))
                .andExpect(status().isOk())
                .andExpect(content().string(stringContainsInOrder(
                        "M1/001", "Wycieczkowiec", "Anna Kowalska", "Jan Kowalski",
                        "10.07.2027 – 17.07.2027 (8 dni)", "Gdynia", "2" + NBSP + "500,00" + NBSP + "zł")));
    }

    @Test
    void detailsShowItemsAmountsAndCruisePortLabel() throws Exception {
        Long id = createCruise().getId();

        mvc.perform(get("/contracts/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().string(stringContainsInOrder(
                        "Biuro Żagiel", "Wycieczkowiec", "Anna Kowalska", "Jan Kowalski",
                        "Port rozpoczęcia rejsu", "Gdynia",
                        "Wycieczka do Gdańska", "W cenie", "150,00" + NBSP + "zł", "w cenie",
                        "Fitness", "Dodatkowo płatna", "50,00" + NBSP + "zł", "2", "100,00" + NBSP + "zł",
                        "Należność razem", "2" + NBSP + "500,00" + NBSP + "zł")));
    }

    @Test
    void soloContractShowsNoCompanionsMessage() throws Exception {
        Long id = contracts.create(new ContractDraft("M1/002", agencyId, annaId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Hurghada", new BigDecimal("3000"),
                List.of(), List.of())).getId();

        mvc.perform(get("/contracts/{id}", id))
                .andExpect(content().string(containsString("Brak osób towarzyszących")))
                .andExpect(content().string(containsString("Miejsce wypoczynku")))
                .andExpect(content().string(not(containsString("Port rozpoczęcia rejsu"))));
    }

    @Test
    void newContractFormListsOnlyPricedServices() throws Exception {
        catalog.createService("Nocleg bez ceny");

        mvc.perform(get("/contracts/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("cennik: 150,00" + NBSP + "zł")))
                .andExpect(content().string(not(containsString("Nocleg bez ceny"))));
    }

    @Test
    void validFormCreatesContractAndRedirectsToDetails() throws Exception {
        mvc.perform(cruiseForm("/contracts"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/contracts/*"));

        TravelContract saved = contracts.findAll().get(0);
        assertThat(saved.getNumber()).isEqualTo("M1/001");
        assertThat(saved.getCompanions()).extracting(p -> p.getId()).containsExactly(janId);
        assertThat(saved.getItems()).hasSize(2);
        assertThat(saved.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void endDateBeforeStartDateShowsFormAgainAndSavesNothing() throws Exception {
        mvc.perform(cruiseForm("/contracts", "endDate", "2027-07-01"))
                .andExpect(status().isOk())
                .andExpect(view().name("contracts/form"))
                .andExpect(content().string(containsString(
                        "Data zakończenia nie może być wcześniejsza niż data rozpoczęcia.")))
                .andExpect(content().string(containsString("value=\"Gdynia\"")));

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void wrongValueTypesAndNegativeQuantityAreReportedInPolish() throws Exception {
        mvc.perform(cruiseForm("/contracts",
                        "basePrice", "dużo",
                        "startDate", "10.07.2027",
                        "items[0].extraQuantity", "-1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Podaj kwotę liczbą, np. 2500 lub 2500.50.")))
                .andExpect(content().string(containsString("Podaj datę w formacie rrrr-mm-dd.")))
                .andExpect(content().string(containsString("Ilość usługi nie może być ujemna.")));

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void clientChosenAsCompanionIsRejected() throws Exception {
        // Druga wartość pola companionIds: Anna jest klientem i zarazem zaznaczoną osobą towarzyszącą.
        mvc.perform(cruiseForm("/contracts").param("companionIds", annaId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Anna Kowalska")))
                .andExpect(view().name("contracts/form"));

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void editFormShowsSavedQuantitiesAndAgreedPrice() throws Exception {
        Long id = createCruise().getId();
        catalog.setPrice(fitnessId, new BigDecimal("80"));

        mvc.perform(get("/contracts/{id}/edit", id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"M1/001\"")))
                .andExpect(content().string(containsString(
                        "cennik: 80,00" + NBSP + "zł; dodatkowo na umowie: 50,00" + NBSP + "zł")));
    }

    @Test
    void updateKeepsAgreedPriceAndChangesQuantity() throws Exception {
        Long id = createCruise().getId();
        catalog.setPrice(fitnessId, new BigDecimal("80"));

        mvc.perform(cruiseForm("/contracts/" + id, "items[0].extraQuantity", "3"))
                .andExpect(redirectedUrl("/contracts/" + id));

        TravelContract updated = contracts.get(id);
        assertThat(updated.totalAmount()).isEqualTo(new BigDecimal("2550.00"));
    }

    @Test
    void deleteRemovesContract() throws Exception {
        Long id = createCruise().getId();

        mvc.perform(post("/contracts/{id}/delete", id))
                .andExpect(redirectedUrl("/contracts"));

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void missingContractGivesNotFoundPage() throws Exception {
        mvc.perform(get("/contracts/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Umowa o identyfikatorze 999999 nie istnieje.")));
    }

    @Test
    void homePageRedirectsToContracts() throws Exception {
        mvc.perform(get("/"))
                .andExpect(redirectedUrl("/contracts"));
    }
}

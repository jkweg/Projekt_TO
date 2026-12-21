package pl.agh.to.biuropodrozy.fulfillment;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Strona z listą zamówień wykonawcy. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ProviderOrdersControllerTest {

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
    private ServiceProviderService providers;

    @Autowired
    private ContractService contracts;

    private MockMvc mvc;
    private Long lotId;
    private Long wizzId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        Long agencyId = agencies.create("Biuro Żagiel").getId();
        Long annaId = people.create("Anna", "Kowalska").getId();
        Long janId = people.create("Jan", "Kowalski").getId();
        lotId = providers.create("LOT", ProviderType.AIRLINE).getId();
        wizzId = providers.create("Wizz", ProviderType.AIRLINE).getId();
        Long lotFlight = catalog.createService("Lot do Rodos", ServiceCategory.FLIGHT, lotId).getId();
        catalog.setPrice(lotFlight, new BigDecimal("800"));
        contracts.create(new ContractDraft("U/1", agencyId, annaId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Rodos", new BigDecimal("3000"),
                List.of(janId), List.of(new ItemLine(lotFlight, 2, ItemCharge.INCLUDED))));
    }

    @Test
    void pageShowsWhoWhatAndWhen() throws Exception {
        mvc.perform(get("/providers/{id}/orders", lotId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zamówienia dla wykonawcy: LOT")))
                .andExpect(content().string(containsString("Anna Kowalska")))
                .andExpect(content().string(containsString("Jan Kowalski")))
                .andExpect(content().string(containsString("Lot do Rodos × 2")))
                .andExpect(content().string(containsString("01.08.2027 – 08.08.2027 (8 dni)")))
                .andExpect(content().string(containsString("U/1")));
    }

    @Test
    void pageDoesNotShowPricesOrOtherProvidersOrders() throws Exception {
        mvc.perform(get("/providers/{id}/orders", wizzId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Brak zamówień")))
                .andExpect(content().string(not(containsString("Anna Kowalska"))));
        mvc.perform(get("/providers/{id}/orders", lotId))
                .andExpect(content().string(not(containsString("800,00"))))
                .andExpect(content().string(not(containsString("3\u00a0000,00"))));
    }

    @Test
    void unknownProviderGives404() throws Exception {
        mvc.perform(get("/providers/{id}/orders", 999_999L)).andExpect(status().isNotFound());
    }

    @Test
    void providersListLinksToOrders() throws Exception {
        mvc.perform(get("/providers"))
                .andExpect(content().string(containsString("/providers/" + lotId + "/orders")));
    }
}

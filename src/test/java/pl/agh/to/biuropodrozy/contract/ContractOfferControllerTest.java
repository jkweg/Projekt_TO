package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Formularz umowy: podpowiedzi o kategorii i regułach oferty oraz odrzucenie umowy niezgodnej z ofertą. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ContractOfferControllerTest {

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
    private Long agencyId;
    private Long annaId;
    private Long fitnessId;
    private Long legacyId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        agencyId = agencies.create("Biuro Żagiel").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        Long spaId = providers.create("SPA Relax", ProviderType.SPA).getId();
        fitnessId = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();
        legacyId = catalog.createService("Wycieczka stara").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(legacyId, new BigDecimal("150"));
    }

    private MockHttpServletRequestBuilder form(String holidayType, String includedFitness, String extraFitness) {
        return post("/contracts")
                .param("number", "M2/001")
                .param("agencyId", agencyId.toString())
                .param("clientId", annaId.toString())
                .param("holidayType", holidayType)
                .param("startDate", "2027-07-10")
                .param("endDate", "2027-07-17")
                .param("place", "Gdynia")
                .param("basePrice", "2400")
                .param("items[0].serviceId", fitnessId.toString())
                .param("items[0].includedQuantity", includedFitness)
                .param("items[0].extraQuantity", extraFitness);
    }

    @Test
    void newContractFormShowsCategoryProviderAndRulesOfEachType() throws Exception {
        mvc.perform(get("/contracts/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kategoria i wykonawca")))
                .andExpect(content().string(containsString("SPA Relax")))
                .andExpect(content().string(containsString("data-rule-cruise=\"Płatne\"")))
                .andExpect(content().string(containsString("data-rule-all-inclusive=\"W cenie\"")))
                .andExpect(content().string(containsString("data-rule-dynamic-package=\"Niedostępne\"")))
                .andExpect(content().string(containsString("bez kategorii")));
    }

    @Test
    void paidServiceIncludedInPriceIsRejectedWithMessage() throws Exception {
        mvc.perform(form("CRUISE", "1", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("nie może być wliczona w cenę")));

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void includedServiceChargedExtraIsRejectedWithMessage() throws Exception {
        mvc.perform(form("ALL_INCLUSIVE", "", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("zawsze w cenie")));

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void contractAgreeingWithOfferIsSaved() throws Exception {
        mvc.perform(form("CRUISE", "", "2"))
                .andExpect(status().is3xxRedirection());

        assertThat(contracts.findAll()).hasSize(1);
        assertThat(contracts.findAll().get(0).totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void dynamicPackageWithoutServicesShowsMessage() throws Exception {
        mvc.perform(form("DYNAMIC_PACKAGE", "", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("wymaga zamówienia co najmniej jednej usługi")));
    }

    @Test
    void walletFieldIsShownAndSuggestedInNewContractForm() throws Exception {
        mvc.perform(get("/contracts/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Portfel pasażera (zł)")))
                .andExpect(content().string(containsString("value=\"1000\"")));
    }

    @Test
    void cruiseWalletReducesAmountDueAndIsShownInDetails() throws Exception {
        mvc.perform(form("CRUISE", "", "30").param("passengerWallet", "1000"))
                .andExpect(status().is3xxRedirection());

        Long id = contracts.findAll().get(0).getId();
        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2900.00"));
        mvc.perform(get("/contracts/{id}", id))
                .andExpect(content().string(containsString("Portfel pasażera")))
                .andExpect(content().string(containsString("Pokryte z portfela pasażera")));
    }

    @Test
    void walletOnAllInclusiveIsIgnoredByTheFormBecauseFieldIsHidden() throws Exception {
        mvc.perform(form("ALL_INCLUSIVE", "1", "").param("passengerWallet", "1000"))
                .andExpect(status().is3xxRedirection());

        assertThat(contracts.findAll().get(0).getPassengerWallet()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void walletThatIsNotANumberShowsReadableMessage() throws Exception {
        mvc.perform(form("CRUISE", "", "2").param("passengerWallet", "dużo"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Podaj kwotę liczbą")));

        assertThat(contracts.findAll()).isEmpty();
    }

    private Long createCruiseWithWallet(String wallet) {
        return contracts.create(new ContractDraft("M2/009", agencyId, annaId, HolidayType.CRUISE,
                java.time.LocalDate.of(2027, 7, 10), java.time.LocalDate.of(2027, 7, 17), "Gdynia",
                new BigDecimal("2400"), new BigDecimal(wallet), java.util.List.of(), java.util.List.of())).getId();
    }

    @Test
    void detailsOfferOnlyServicesAllowedAsExtra() throws Exception {
        Long id = createCruiseWithWallet("1000");

        mvc.perform(get("/contracts/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zamów usługę dodatkową")))
                .andExpect(content().string(containsString("Fitness")))
                .andExpect(content().string(containsString("Wycieczka stara")));
    }

    @Test
    void orderingExtraRedirectsWithMessageAndUpdatesAmount() throws Exception {
        Long id = createCruiseWithWallet("0");

        mvc.perform(post("/contracts/{id}/extras", id).param("serviceId", fitnessId.toString()).param("quantity", "2"))
                .andExpect(redirectedUrl("/contracts/" + id))
                .andExpect(flash().attribute("successMessage", containsString("Zamówiono usługę „Fitness”")));

        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void orderAgainstOfferShowsErrorMessage() throws Exception {
        Long id = createCruiseWithWallet("0");

        mvc.perform(post("/contracts/{id}/extras", id).param("serviceId", fitnessId.toString()).param("quantity", "0"))
                .andExpect(redirectedUrl("/contracts/" + id))
                .andExpect(flash().attribute("errorMessage", containsString("Zamówienie usługi: Ilość")));
        mvc.perform(post("/contracts/{id}/extras", id).param("serviceId", fitnessId.toString()).param("quantity", "dużo"))
                .andExpect(flash().attribute("errorMessage", containsString("Podaj ilość liczbą całkowitą")));

        assertThat(contracts.get(id).getItems()).isEmpty();
    }

    @Test
    void cancellingExtraRemovesItFromContract() throws Exception {
        Long id = createCruiseWithWallet("0");
        contracts.orderExtra(id, fitnessId, 1);
        Long itemId = contracts.get(id).getItems().get(0).getId();

        mvc.perform(post("/contracts/{id}/items/{itemId}/delete", id, itemId))
                .andExpect(redirectedUrl("/contracts/" + id))
                .andExpect(flash().attribute("successMessage", containsString("Wycofano usługę dodatkową")));

        assertThat(contracts.get(id).getItems()).isEmpty();
    }

    @Test
    void contractWithPaymentsIsNotDeletedAndUserSeesWhy() throws Exception {
        Long id = createCruiseWithWallet("0");
        contracts.recordPayment(id, new BigDecimal("100"), java.time.LocalDate.of(2027, 6, 1), null);

        mvc.perform(post("/contracts/{id}/delete", id))
                .andExpect(redirectedUrl("/contracts/" + id))
                .andExpect(flash().attribute("errorMessage", containsString("zaksięgowane wpłaty")));

        assertThat(contracts.findAll()).hasSize(1);
    }
}

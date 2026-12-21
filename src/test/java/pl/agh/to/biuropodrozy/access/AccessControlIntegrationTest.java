package pl.agh.to.biuropodrozy.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Uprawnienia ról sprawdzone na prawdziwych żądaniach: biuro, księgowość i wykonawca. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class AccessControlIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private ContractService contracts;

    private MockMvc mvc;
    private Long contractId;
    private Long lotId;
    private Long wizzId;
    private CurrentUser lot;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        Long agencyId = agencies.create("Biuro Żagiel").getId();
        Long annaId = people.create("Anna", "Kowalska").getId();
        lotId = providers.create("LOT", ProviderType.AIRLINE).getId();
        wizzId = providers.create("Wizz", ProviderType.AIRLINE).getId();
        lot = new CurrentUser(UserRole.PROVIDER, lotId, "Wykonawca: LOT");
        contractId = contracts.create(new ContractDraft("U/1", agencyId, annaId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Rodos", new BigDecimal("3000"),
                List.of(), List.of())).getId();
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, CurrentUser user) {
        return request.sessionAttr(CurrentUser.SESSION_KEY, user);
    }

    @Test
    void agencyWorksAsInM1() throws Exception {
        mvc.perform(get("/contracts")).andExpect(status().isOk());
        mvc.perform(get("/contracts/new")).andExpect(status().isOk());
        mvc.perform(get("/contracts/{id}/edit", contractId)).andExpect(status().isOk());
        mvc.perform(get("/services")).andExpect(status().isOk());
        mvc.perform(get("/providers")).andExpect(status().isOk());
        mvc.perform(get("/accounting")).andExpect(status().isOk());
    }

    @Test
    void agencyCannotRecordPaymentsButSeesSettlementReadOnly() throws Exception {
        mvc.perform(post("/accounting/contracts/{id}/payments", contractId)
                        .param("amount", "100").param("paidOn", "2027-06-01"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Rejestr wpłat prowadzi księgowość")));

        assertThat(contracts.get(contractId).getPayments()).isEmpty();
        mvc.perform(get("/accounting/contracts/{id}", contractId))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Zaksięguj wpłatę"))))
                .andExpect(content().string(containsString("Wpłaty rejestruje księgowość")));
    }

    @Test
    void accountingSeesContractsButCannotChangeThem() throws Exception {
        CurrentUser accounting = CurrentUser.accounting();

        mvc.perform(as(get("/contracts"), accounting))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("U/1")))
                .andExpect(content().string(not(containsString("Nowa umowa"))));
        mvc.perform(as(get("/contracts/{id}", contractId), accounting))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Edytuj"))))
                .andExpect(content().string(not(containsString("Usuń umowę"))))
                .andExpect(content().string(not(containsString("Zamów usługę dodatkową"))));
        mvc.perform(as(get("/contracts/new"), accounting)).andExpect(status().isForbidden());
        mvc.perform(as(get("/contracts/{id}/edit", contractId), accounting)).andExpect(status().isForbidden());
        mvc.perform(as(post("/contracts/{id}/delete", contractId), accounting)).andExpect(status().isForbidden());
        mvc.perform(as(post("/contracts/{id}/extras", contractId).param("serviceId", "1").param("quantity", "1"),
                accounting)).andExpect(status().isForbidden());

        assertThat(contracts.findAll()).hasSize(1);
    }

    @Test
    void accountingCannotOpenCatalogPeopleProvidersOrImport() throws Exception {
        CurrentUser accounting = CurrentUser.accounting();

        for (String path : new String[] {"/services", "/people", "/agencies", "/providers", "/csv", "/csv/export"}) {
            mvc.perform(as(get(path), accounting)).andExpect(status().isForbidden());
        }
    }

    @Test
    void accountingRecordsPayments() throws Exception {
        CurrentUser accounting = CurrentUser.accounting();

        mvc.perform(as(post("/accounting/contracts/{id}/payments", contractId)
                        .param("amount", "100").param("paidOn", "2027-06-01"), accounting))
                .andExpect(status().is3xxRedirection());
        mvc.perform(as(get("/accounting/contracts/{id}", contractId), accounting))
                .andExpect(content().string(containsString("Zaksięguj wpłatę")));

        assertThat(contracts.get(contractId).getPayments()).hasSize(1);
    }

    @Test
    void providerSeesOnlyItsOwnOrders() throws Exception {
        mvc.perform(as(get("/providers/{id}/orders", lotId), lot))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Moje zamówienia")))
                .andExpect(content().string(not(containsString("Księgowość</a>"))));
        mvc.perform(as(get("/providers/{id}/orders", wizzId), lot)).andExpect(status().isForbidden());
    }

    @Test
    void providerCannotSeeContractsMoneyOrCatalog() throws Exception {
        for (String path : new String[] {"/contracts", "/accounting", "/services", "/people", "/agencies",
                "/providers", "/csv/export"}) {
            mvc.perform(as(get(path), lot)).andExpect(status().isForbidden());
        }
        mvc.perform(as(get("/contracts/{id}", contractId), lot)).andExpect(status().isForbidden());
        mvc.perform(as(post("/providers/{id}/delete", lotId), lot)).andExpect(status().isForbidden());

        assertThat(providers.findAll()).hasSize(2);
    }

    @Test
    void forbiddenPageKeepsUserSwitcher() throws Exception {
        mvc.perform(as(get("/contracts"), lot))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Brak dostępu")))
                .andExpect(content().string(containsString("nie ma dostępu do tej strony")))
                .andExpect(content().string(containsString("Użytkownik:")));
    }

    @Test
    void notFoundPageKeepsRoleSpecificNavigation() throws Exception {
        mvc.perform(as(get("/accounting/contracts/{id}", 999_999L), CurrentUser.accounting()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Użytkownik:")))
                .andExpect(content().string(not(containsString("Usługi i cennik"))));
    }

    @Test
    void switchingUserIsAlwaysPossibleEvenWhenOtherPagesAreForbidden() throws Exception {
        mvc.perform(as(post("/session/switch").param("user", "AGENCY"), lot))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void stylesAreAvailableToEveryone() throws Exception {
        mvc.perform(as(get("/css/app.css"), lot)).andExpect(status().isOk());
    }

    @Test
    void navigationDependsOnRole() throws Exception {
        mvc.perform(get("/contracts"))
                .andExpect(content().string(containsString("Usługi i cennik")))
                .andExpect(content().string(containsString("Import / eksport CSV")));
        mvc.perform(as(get("/accounting"), CurrentUser.accounting()))
                .andExpect(content().string(not(containsString("Usługi i cennik"))))
                .andExpect(content().string(not(containsString("Import / eksport CSV"))));
    }
}

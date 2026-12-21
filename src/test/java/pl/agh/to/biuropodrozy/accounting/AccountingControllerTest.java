package pl.agh.to.biuropodrozy.accounting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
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
import pl.agh.to.biuropodrozy.access.CurrentUser;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.PaymentStatus;
import pl.agh.to.biuropodrozy.person.PersonService;

/** Strony księgowości: zestawienie, rozliczenie umowy i rejestracja wpłat. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class AccountingControllerTest {

    private static final String NBSP = "\u00a0";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private ContractService contracts;

    @Autowired
    private AccountingService accounting;

    private MockMvc mvc;
    private Long agencyId;
    private Long annaId;
    private Long firstId;
    private Long secondId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        agencyId = agencies.create("Biuro Żagiel").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        firstId = createContract("M2/001", "3000");
        secondId = createContract("M2/002", "1000");
    }

    private Long createContract(String number, String basePrice) {
        return contracts.create(new ContractDraft(number, agencyId, annaId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Rodos", new BigDecimal(basePrice),
                List.of(), List.of())).getId();
    }

    @Test
    void listShowsAllContractsWithAmountsAndTotals() throws Exception {
        accounting.recordPayment(firstId, new BigDecimal("1000"), LocalDate.of(2027, 6, 1), null);

        mvc.perform(get("/accounting"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("M2/001")))
                .andExpect(content().string(containsString("M2/002")))
                .andExpect(content().string(containsString("Częściowo opłacona")))
                .andExpect(content().string(containsString("Nieopłacona")))
                .andExpect(content().string(containsString("4" + NBSP + "000,00" + NBSP + "zł")))
                .andExpect(content().string(containsString("3" + NBSP + "000,00" + NBSP + "zł")));
    }

    @Test
    void listCanBeFilteredByStatus() throws Exception {
        accounting.recordPayment(firstId, new BigDecimal("3000"), LocalDate.of(2027, 6, 1), null);

        mvc.perform(get("/accounting").param("status", "PAID"))
                .andExpect(content().string(containsString("M2/001")))
                .andExpect(content().string(not(containsString("M2/002"))));
        assertThat(accounting.statements(PaymentStatus.UNPAID)).hasSize(1);
        assertThat(accounting.statements(null)).hasSize(2);
    }

    @Test
    void paymentIsRecordedAndBalanceShown() throws Exception {
        mvc.perform(post("/accounting/contracts/{id}/payments", firstId).sessionAttr(CurrentUser.SESSION_KEY, CurrentUser.accounting())
                        .param("amount", "1200.50").param("paidOn", "2027-06-01").param("description", "Zaliczka"))
                .andExpect(redirectedUrl("/accounting/contracts/" + firstId))
                .andExpect(flash().attribute("successMessage",
                        containsString("Zaksięgowano wpłatę 1" + NBSP + "200,50" + NBSP + "zł")));

        mvc.perform(get("/accounting/contracts/{id}", firstId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zaliczka")))
                .andExpect(content().string(containsString("1" + NBSP + "799,50" + NBSP + "zł")));
    }

    @Test
    void invalidPaymentIsRejectedWithMessage() throws Exception {
        mvc.perform(post("/accounting/contracts/{id}/payments", firstId).sessionAttr(CurrentUser.SESSION_KEY, CurrentUser.accounting())
                        .param("amount", "0").param("paidOn", "2027-06-01"))
                .andExpect(redirectedUrl("/accounting/contracts/" + firstId))
                .andExpect(flash().attribute("errorMessage", containsString("większa od zera")));
        mvc.perform(post("/accounting/contracts/{id}/payments", firstId).sessionAttr(CurrentUser.SESSION_KEY, CurrentUser.accounting())
                        .param("amount", "dużo").param("paidOn", "2027-06-01"))
                .andExpect(flash().attribute("errorMessage", containsString("Podaj kwotę liczbą")));
        mvc.perform(post("/accounting/contracts/{id}/payments", firstId).sessionAttr(CurrentUser.SESSION_KEY, CurrentUser.accounting()).param("amount", "100"))
                .andExpect(flash().attribute("errorMessage", containsString("Data wpłaty")));

        assertThat(contracts.get(firstId).getPayments()).isEmpty();
    }

    @Test
    void paymentCanBeDeleted() throws Exception {
        accounting.recordPayment(firstId, new BigDecimal("500"), LocalDate.of(2027, 6, 1), null);
        Long paymentId = contracts.get(firstId).getPayments().get(0).getId();

        mvc.perform(post("/accounting/contracts/{id}/payments/{paymentId}/delete", firstId, paymentId).sessionAttr(CurrentUser.SESSION_KEY, CurrentUser.accounting()))
                .andExpect(redirectedUrl("/accounting/contracts/" + firstId))
                .andExpect(flash().attribute("successMessage", containsString("Usunięto wpłatę")));

        assertThat(contracts.get(firstId).getPayments()).isEmpty();
    }

    @Test
    void unknownContractGives404() throws Exception {
        mvc.perform(get("/accounting/contracts/{id}", 999_999L)).andExpect(status().isNotFound());
    }

    @Test
    void contractDetailsShowSettlementSummary() throws Exception {
        accounting.recordPayment(secondId, new BigDecimal("1000"), LocalDate.of(2027, 6, 1), "Całość");

        mvc.perform(get("/contracts/{id}", secondId))
                .andExpect(content().string(containsString("Rozliczenie")))
                .andExpect(content().string(containsString("Całość")))
                .andExpect(content().string(containsString("Opłacona")));
    }
}

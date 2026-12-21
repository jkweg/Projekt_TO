package pl.agh.to.biuropodrozy.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Przełączanie użytkownika, strona startowa zależna od roli i przełącznik w nagłówku. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class UserSwitchControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private UserSwitchService users;

    private MockMvc mvc;
    private Long lotId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        lotId = providers.create("LOT", ProviderType.AIRLINE).getId();
    }

    @Test
    void withoutChoiceUserIsAgencyAndHomeLeadsToContracts() throws Exception {
        mvc.perform(get("/")).andExpect(redirectedUrl("/contracts"));
    }

    @Test
    void switchingToAccountingStoresUserInSession() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mvc.perform(post("/session/switch").param("user", "ACCOUNTING").session(session))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("successMessage", "Pracujesz jako: Księgowość."));

        assertThat(CurrentUser.from(session)).isEqualTo(CurrentUser.accounting());
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/accounting"));
    }

    @Test
    void switchingToProviderLeadsToItsOrders() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mvc.perform(post("/session/switch").param("user", "PROVIDER:" + lotId).session(session))
                .andExpect(flash().attribute("successMessage", "Pracujesz jako: Wykonawca: LOT."));

        assertThat(CurrentUser.from(session).providerId()).isEqualTo(lotId);
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/providers/" + lotId + "/orders"));
    }

    @Test
    void switchingBackToAgencyRestoresDefault() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/session/switch").param("user", "ACCOUNTING").session(session));

        mvc.perform(post("/session/switch").param("user", "AGENCY").session(session));

        assertThat(CurrentUser.from(session).isAgency()).isTrue();
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/contracts"));
    }

    @Test
    void unknownUserIsRejectedAndSessionKeepsPreviousUser() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/session/switch").param("user", "ACCOUNTING").session(session));

        mvc.perform(post("/session/switch").param("user", "ADMIN").session(session))
                .andExpect(flash().attribute("errorMessage", containsString("Nieznany użytkownik")));
        mvc.perform(post("/session/switch").param("user", "PROVIDER:abc").session(session))
                .andExpect(flash().attribute("errorMessage", containsString("Nieznany użytkownik")));
        mvc.perform(post("/session/switch").param("user", "PROVIDER:999999").session(session))
                .andExpect(flash().attribute("errorMessage", containsString("nie istnieje")));
        mvc.perform(post("/session/switch").session(session))
                .andExpect(flash().attribute("errorMessage", containsString("Wybierz użytkownika")));

        assertThat(CurrentUser.from(session)).isEqualTo(CurrentUser.accounting());
    }

    @Test
    void choicesListAgencyAccountingAndEachProvider() {
        providers.create("Allianz", ProviderType.INSURER);

        assertThat(users.choices()).extracting(UserChoice::label)
                .containsExactly("Biuro podróży", "Księgowość", "Wykonawca: Allianz", "Wykonawca: LOT");
    }

    @Test
    void headerShowsSwitcherWithSelectedUser() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/session/switch").param("user", "ACCOUNTING").session(session));

        mvc.perform(get("/accounting").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Użytkownik:")))
                .andExpect(content().string(containsString("value=\"ACCOUNTING\"")))
                .andExpect(content().string(containsString("selected=\"selected\"")))
                .andExpect(content().string(containsString("Wykonawca: LOT")));
    }
}

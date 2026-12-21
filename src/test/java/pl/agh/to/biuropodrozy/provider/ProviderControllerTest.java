package pl.agh.to.biuropodrozy.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;

@SpringBootTest
@Import(DatabaseCleaner.class)
class ProviderControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private ServiceProviderService providers;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void validFormCreatesProviderAndShowsItOnList() throws Exception {
        mvc.perform(post("/providers").param("name", " LOT ").param("type", "AIRLINE"))
                .andExpect(redirectedUrl("/providers"))
                .andExpect(flash().attribute("successMessage", "Dodano wykonawcę „LOT”."));

        assertThat(providers.findAll()).extracting(ServiceProvider::getName).containsExactly("LOT");
        mvc.perform(get("/providers"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("LOT")))
                .andExpect(content().string(containsString("Linie lotnicze")));
    }

    @Test
    void missingTypeShowsFormAgainAndSavesNothing() throws Exception {
        mvc.perform(post("/providers").param("name", "LOT").param("type", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("providers/list"))
                .andExpect(content().string(containsString("Pole „Rodzaj wykonawcy” jest wymagane.")));

        assertThat(providers.findAll()).isEmpty();
    }

    @Test
    void unknownTypeIsReportedInPolish() throws Exception {
        mvc.perform(post("/providers").param("name", "LOT").param("type", "ROCKET"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Wybierz rodzaj wykonawcy z listy.")));

        assertThat(providers.findAll()).isEmpty();
    }

    @Test
    void duplicateNameShowsMessage() throws Exception {
        providers.create("LOT", ProviderType.AIRLINE);

        mvc.perform(post("/providers").param("name", "lot").param("type", "AIRLINE"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Wykonawca o nazwie „lot” już istnieje.")));
    }

    @Test
    void editFormShowsSavedValuesAndUpdateSavesNewOnes() throws Exception {
        Long id = providers.create("Neptun", ProviderType.HOTEL_OR_SHIP).getId();

        mvc.perform(get("/providers/{id}/edit", id))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Neptun\"")))
                .andExpect(content().string(containsString("Zapisz dane")));

        mvc.perform(post("/providers/{id}", id).param("name", "Neptun Spa").param("type", "SPA"))
                .andExpect(redirectedUrl("/providers"));

        assertThat(providers.get(id).getName()).isEqualTo("Neptun Spa");
        assertThat(providers.get(id).getType()).isEqualTo(ProviderType.SPA);
    }

    @Test
    void deleteRemovesProvider() throws Exception {
        Long id = providers.create("Neptun", ProviderType.HOTEL_OR_SHIP).getId();

        mvc.perform(post("/providers/{id}/delete", id))
                .andExpect(redirectedUrl("/providers"))
                .andExpect(flash().attribute("successMessage", "Usunięto wykonawcę „Neptun”."));

        assertThat(providers.findAll()).isEmpty();
    }

    @Test
    void missingProviderGivesNotFoundPage() throws Exception {
        mvc.perform(get("/providers/{id}/edit", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Wykonawca o identyfikatorze 999999 nie istnieje.")));
    }
}

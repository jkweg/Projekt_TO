package pl.agh.to.biuropodrozy.agency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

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
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.person.PersonService;

@SpringBootTest
@Import(DatabaseCleaner.class)
class TravelAgencyControllerTest {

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

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void validFormCreatesAgencyAndRedirectsToList() throws Exception {
        mvc.perform(post("/agencies").param("name", "  Biuro Żagiel  "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agencies"))
                .andExpect(flash().attribute("successMessage", "Dodano biuro „Biuro Żagiel”."));

        assertThat(agencies.findAll()).extracting(TravelAgency::getName).containsExactly("Biuro Żagiel");
        mvc.perform(get("/agencies"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Biuro Żagiel")));
    }

    @Test
    void blankNameShowsFormAgainWithMessageAndSavesNothing() throws Exception {
        mvc.perform(post("/agencies").param("name", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("agencies/list"))
                .andExpect(content().string(containsString("Pole „Nazwa biura” jest wymagane.")));

        assertThat(agencies.findAll()).isEmpty();
    }

    @Test
    void invalidRenameKeepsPreviousNameAndShowsEditForm() throws Exception {
        Long id = agencies.create("Atlas").getId();

        mvc.perform(post("/agencies/{id}", id).param("name", "x".repeat(201)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("może mieć najwyżej 200 znaków")))
                .andExpect(content().string(containsString("Zapisz nazwę")));

        assertThat(agencies.get(id).getName()).isEqualTo("Atlas");
    }

    @Test
    void renameSavesNewName() throws Exception {
        Long id = agencies.create("Atlas").getId();

        mvc.perform(post("/agencies/{id}", id).param("name", "Atlas Tour"))
                .andExpect(redirectedUrl("/agencies"));

        assertThat(agencies.get(id).getName()).isEqualTo("Atlas Tour");
    }

    @Test
    void agencyWithContractIsNotDeletedAndUserSeesContractNumbers() throws Exception {
        Long agencyId = agencies.create("Atlas").getId();
        Long clientId = people.create("Anna", "Kowalska").getId();
        contracts.create(new ContractDraft("M1/001", agencyId, clientId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Hurghada", new BigDecimal("3000"),
                List.of(), List.of()));

        mvc.perform(post("/agencies/{id}/delete", agencyId))
                .andExpect(redirectedUrl("/agencies"))
                .andExpect(flash().attribute("errorMessage", containsString("występuje w umowach: M1/001")));

        assertThat(agencies.findAll()).hasSize(1);
    }

    @Test
    void agencyWithoutContractsIsDeleted() throws Exception {
        Long id = agencies.create("Atlas").getId();

        mvc.perform(post("/agencies/{id}/delete", id))
                .andExpect(redirectedUrl("/agencies"))
                .andExpect(flash().attribute("successMessage", "Usunięto biuro „Atlas”."));

        assertThat(agencies.findAll()).isEmpty();
    }
}

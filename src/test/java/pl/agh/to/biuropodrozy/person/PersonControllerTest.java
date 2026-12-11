package pl.agh.to.biuropodrozy.person;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
class PersonControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private PersonService people;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void validFormCreatesPersonWithPolishCharacters() throws Exception {
        mvc.perform(post("/people").param("firstName", "Łucja").param("lastName", "Żółkiewska"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/people"));

        assertThat(people.findAll()).extracting(Person::fullName).containsExactly("Łucja Żółkiewska");
    }

    @Test
    void missingLastNameShowsFormAgainAndKeepsTypedFirstName() throws Exception {
        mvc.perform(post("/people").param("firstName", "Anna").param("lastName", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("people/list"))
                .andExpect(content().string(containsString("Pole „Nazwisko” jest wymagane.")))
                .andExpect(content().string(containsString("value=\"Anna\"")));

        assertThat(people.findAll()).isEmpty();
    }

    @Test
    void listIsSortedAlphabeticallyWithPolishLetters() throws Exception {
        people.create("Ewa", "Mazur");
        people.create("Adam", "Łukasik");
        people.create("Jan", "Lis");

        mvc.perform(get("/people"))
                .andExpect(status().isOk())
                .andExpect(content().string(stringContainsInOrder("Lis", "Łukasik", "Mazur")));
    }

    @Test
    void editChangesBothNames() throws Exception {
        Long id = people.create("Anna", "Kowalska").getId();

        mvc.perform(post("/people/{id}", id).param("firstName", "Anna Maria").param("lastName", "Nowak"))
                .andExpect(redirectedUrl("/people"));

        assertThat(people.get(id).fullName()).isEqualTo("Anna Maria Nowak");
    }
}

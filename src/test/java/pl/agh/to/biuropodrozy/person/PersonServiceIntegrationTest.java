package pl.agh.to.biuropodrozy.person;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Test bez transakcji testowej: każda operacja serwisu jest zatwierdzana,
 * a odczyt odbywa się w nowym kontekście, czyli rzeczywiście z bazy.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class PersonServiceIntegrationTest {

    @Autowired
    private PersonService service;

    @Autowired
    private PersonRepository repository;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @Test
    void createsAndReadsPersonWithPolishCharacters() {
        Long id = service.create("Łucja", " Żółkiewska ").getId();

        Person stored = service.get(id);
        assertThat(stored.getFirstName()).isEqualTo("Łucja");
        assertThat(stored.getLastName()).isEqualTo("Żółkiewska");
    }

    @Test
    void listsPeopleSortedByLastNameThenFirstName() {
        service.create("Jan", "Kowalski");
        service.create("Anna", "Kowalska");
        service.create("Piotr", "Adamski");

        assertThat(service.findAll()).extracting(Person::fullName)
                .containsExactly("Piotr Adamski", "Anna Kowalska", "Jan Kowalski");
    }

    @Test
    void polishLettersAreSortedAlphabeticallyNotByCharacterCode() {
        service.create("Ewa", "Mazur");
        service.create("Adam", "Łukasik");
        service.create("Jan", "Lis");
        service.create("Zofia", "Żak");
        service.create("Ola", "Zając");

        assertThat(service.findAll()).extracting(Person::fullName)
                .containsExactly("Jan Lis", "Adam Łukasik", "Ewa Mazur", "Ola Zając", "Zofia Żak");
    }

    @Test
    void changeNamePersistsBothFields() {
        Long id = service.create("Anna", "Kowalska").getId();

        service.changeName(id, "Anna", "Nowak");

        assertThat(service.get(id).fullName()).isEqualTo("Anna Nowak");
    }

    @Test
    void rejectsBlankDataAndKeepsDatabaseUnchanged() {
        Long id = service.create("Anna", "Kowalska").getId();

        assertThatThrownBy(() -> service.create("", "Nowak"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.changeName(id, "Joanna", "  "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(repository.count()).isEqualTo(1);
        assertThat(service.get(id).fullName()).isEqualTo("Anna Kowalska");
    }

    @Test
    void deletesPerson() {
        Long id = service.create("Jan", "Kowalski").getId();

        service.delete(id);

        assertThat(repository.existsById(id)).isFalse();
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(NotFoundException.class);
    }
}

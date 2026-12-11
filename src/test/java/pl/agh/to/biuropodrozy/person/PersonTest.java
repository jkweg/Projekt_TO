package pl.agh.to.biuropodrozy.person;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PersonTest {

    @Test
    void createsPersonWithStrippedNamesAndFullName() {
        Person person = new Person(" Anna ", " Kowalska ");

        assertThat(person.getFirstName()).isEqualTo("Anna");
        assertThat(person.getLastName()).isEqualTo("Kowalska");
        assertThat(person.fullName()).isEqualTo("Anna Kowalska");
    }

    @Test
    void rejectsBlankFirstNameOrLastName() {
        assertThatThrownBy(() -> new Person(" ", "Kowalska"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Imię");
        assertThatThrownBy(() -> new Person("Anna", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nazwisko");
    }

    @Test
    void changeNameIsAllOrNothing() {
        Person person = new Person("Anna", "Kowalska");

        // Poprawne imię i błędne nazwisko: żadne pole nie może się zmienić.
        assertThatThrownBy(() -> person.changeName("Joanna", " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(person.fullName()).isEqualTo("Anna Kowalska");

        person.changeName("Anna", "Nowak");
        assertThat(person.fullName()).isEqualTo("Anna Nowak");
    }
}

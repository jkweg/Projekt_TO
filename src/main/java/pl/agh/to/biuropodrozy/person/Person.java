package pl.agh.to.biuropodrozy.person;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.TextRules;

/**
 * Osoba znana biuru: klient podpisujący umowę albo osoba towarzysząca.
 * Rola nie jest zapisana w osobie, tylko wynika z jej powiązania z konkretną umową.
 * Ta sama osoba może podpisać jedną umowę i towarzyszyć komuś na innej.
 */
@Entity
@Table(name = "person")
public class Person {

    public static final int NAME_MAX_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = NAME_MAX_LENGTH)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = NAME_MAX_LENGTH)
    private String lastName;

    /** Wymagany przez JPA. */
    protected Person() {
    }

    public Person(String firstName, String lastName) {
        changeName(firstName, lastName);
    }

    /**
     * Zmienia imię i nazwisko razem: przy błędzie żadne z pól nie zostaje zmienione.
     */
    public void changeName(String newFirstName, String newLastName) {
        String validFirstName = TextRules.requireText(newFirstName, "Imię", NAME_MAX_LENGTH);
        String validLastName = TextRules.requireText(newLastName, "Nazwisko", NAME_MAX_LENGTH);
        this.firstName = validFirstName;
        this.lastName = validLastName;
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String fullName() {
        return firstName + " " + lastName;
    }

    @Override
    public String toString() {
        return "Person[id=" + id + ", name=" + fullName() + "]";
    }
}

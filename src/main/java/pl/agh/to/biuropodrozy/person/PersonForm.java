package pl.agh.to.biuropodrozy.person;

/** Formularz imienia i nazwiska osoby. Poprawność danych sprawdza {@link Person}. */
public class PersonForm {

    private String firstName;
    private String lastName;

    public PersonForm() {
    }

    PersonForm(Person person) {
        this.firstName = person.getFirstName();
        this.lastName = person.getLastName();
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }
}

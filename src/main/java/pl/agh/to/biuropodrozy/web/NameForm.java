package pl.agh.to.biuropodrozy.web;

/**
 * Formularz z jedną nazwą (biuro, usługa). Poprawność nazwy sprawdza model dziedziny,
 * a jego komunikat trafia do formularza.
 */
public class NameForm {

    private String name;

    public NameForm() {
    }

    public NameForm(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

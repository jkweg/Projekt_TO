package pl.agh.to.biuropodrozy.catalog;

/**
 * Formularz usługi: nazwa oraz (opcjonalnie, od m2) kategoria i wykonawca.
 * Przy zmianie nazwy istniejącej usługi liczy się tylko nazwa; kategorię zmienia osobny formularz.
 * Poprawność wszystkich pól sprawdza model dziedziny, a jego komunikat trafia do formularza.
 */
public class ServiceForm extends ClassificationForm {

    private String name;

    public ServiceForm() {
    }

    public ServiceForm(TravelService service) {
        this.name = service.getName();
        setCategory(service.getCategory());
        setProviderId(service.getProvider() == null ? null : service.getProvider().getId());
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    /** Czy formularz podaje kategorię lub wykonawcę, czyli usługa ma być sklasyfikowana. */
    public boolean isClassified() {
        return getCategory() != null || getProviderId() != null;
    }
}

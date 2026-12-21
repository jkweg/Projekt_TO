package pl.agh.to.biuropodrozy.provider;

/**
 * Formularz wykonawcy: nazwa i rodzaj. Poprawność wartości sprawdza {@link ServiceProvider},
 * a jego komunikaty trafiają do formularza.
 */
public class ProviderForm {

    private String name;
    private ProviderType type;

    public ProviderForm() {
    }

    ProviderForm(ServiceProvider provider) {
        this.name = provider.getName();
        this.type = provider.getType();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ProviderType getType() {
        return type;
    }

    public void setType(ProviderType type) {
        this.type = type;
    }
}

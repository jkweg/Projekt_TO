package pl.agh.to.biuropodrozy.catalog;

/** Kategoria i wykonawca usługi. Puste pola oznaczają usługę bez kategorii (jak w m1). */
public class ClassificationForm {

    private ServiceCategory category;
    private Long providerId;

    public ServiceCategory getCategory() {
        return category;
    }

    public void setCategory(ServiceCategory category) {
        this.category = category;
    }

    public Long getProviderId() {
        return providerId;
    }

    public void setProviderId(Long providerId) {
        this.providerId = providerId;
    }
}

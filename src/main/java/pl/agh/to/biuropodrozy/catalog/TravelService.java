package pl.agh.to.biuropodrozy.catalog;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.NamedEntity;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/**
 * Usługa z katalogu biura, np. nocleg, wejście na fitness lub wycieczka.
 * Istnieje niezależnie od umów i cennika: może być w katalogu, zanim dostanie cenę
 * i zanim ktokolwiek ją zamówi. Nazwa usługi jest unikalna.
 *
 * <p>Od m2 usługa może mieć kategorię (wiersz tabeli oferty) i wykonawcę, który ją realizuje.
 * Kategoria i wykonawca występują razem: wykonawca musi być rodzaju przewidzianego dla kategorii
 * (np. fitness realizuje SPA). Usługa bez kategorii działa jak w m1: nie podlega regułom oferty
 * i nie trafia na listy zamówień wykonawców.
 */
@Entity
@Table(name = "travel_service")
@AttributeOverride(name = "name",
        column = @Column(name = "name", nullable = false, unique = true, length = TravelService.NAME_MAX_LENGTH))
public class TravelService extends NamedEntity {

    public static final int NAME_MAX_LENGTH = 150;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 30)
    private ServiceCategory category;

    @ManyToOne
    @JoinColumn(name = "provider_id")
    private ServiceProvider provider;

    /** Wymagany przez JPA. */
    protected TravelService() {
    }

    public TravelService(String name) {
        super(name);
    }

    public TravelService(String name, ServiceCategory category, ServiceProvider provider) {
        super(name);
        classify(category, provider);
    }

    /**
     * Ustala kategorię i wykonawcę usługi albo (dwa razy {@code null}) usuwa klasyfikację.
     * Zmiana jest atomowa: przy błędzie kategoria i wykonawca zostają bez zmian.
     */
    public void classify(ServiceCategory newCategory, ServiceProvider newProvider) {
        if (newCategory == null && newProvider == null) {
            this.category = null;
            this.provider = null;
            return;
        }
        if (newCategory == null) {
            throw new IllegalArgumentException("Wykonawcę można przypisać tylko usłudze z wybraną kategorią.");
        }
        if (!newCategory.isServiceCategory()) {
            throw new IllegalArgumentException("Kategoria „" + newCategory.displayName()
                    + "” nie jest usługą z katalogu: portfel pasażera to kwota zapisana na umowie.");
        }
        if (newProvider == null) {
            throw new IllegalArgumentException("Usługa z kategorii „" + newCategory.displayName()
                    + "” musi mieć wykonawcę.");
        }
        if (newProvider.getType() != newCategory.providerType()) {
            throw new IllegalArgumentException("Usługi z kategorii „" + newCategory.displayName()
                    + "” realizuje wykonawca rodzaju „" + newCategory.providerType().displayName()
                    + "”, a „" + newProvider.getName() + "” to „" + newProvider.getType().displayName() + "”.");
        }
        this.category = newCategory;
        this.provider = newProvider;
    }

    /** Kategoria usługi albo {@code null} dla usługi spoza reguł oferty (jak w m1). */
    public ServiceCategory getCategory() {
        return category;
    }

    /** Wykonawca usługi albo {@code null}, gdy usługa nie ma kategorii. */
    public ServiceProvider getProvider() {
        return provider;
    }

    public boolean isClassified() {
        return category != null;
    }

    @Override
    protected String nameLabel() {
        return "Nazwa usługi";
    }

    @Override
    protected int nameMaxLength() {
        return NAME_MAX_LENGTH;
    }
}

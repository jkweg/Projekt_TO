package pl.agh.to.biuropodrozy.catalog;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.NamedEntity;

/**
 * Usługa z katalogu biura, np. nocleg, wejście na fitness lub wycieczka.
 * Istnieje niezależnie od umów i cennika: może być w katalogu, zanim dostanie cenę
 * i zanim ktokolwiek ją zamówi. Nazwa usługi jest unikalna.
 */
@Entity
@Table(name = "travel_service")
@AttributeOverride(name = "name",
        column = @Column(name = "name", nullable = false, unique = true, length = TravelService.NAME_MAX_LENGTH))
public class TravelService extends NamedEntity {

    public static final int NAME_MAX_LENGTH = 150;

    /** Wymagany przez JPA. */
    protected TravelService() {
    }

    public TravelService(String name) {
        super(name);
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

package pl.agh.to.biuropodrozy.agency;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.NamedEntity;

/**
 * Biuro podróży, które zawiera umowy z klientami.
 * Jedno biuro może mieć wiele umów; umowa zawsze wskazuje dokładnie jedno biuro.
 */
@Entity
@Table(name = "travel_agency")
@AttributeOverride(name = "name", column = @Column(name = "name", nullable = false, length = TravelAgency.NAME_MAX_LENGTH))
public class TravelAgency extends NamedEntity {

    public static final int NAME_MAX_LENGTH = 200;

    /** Wymagany przez JPA. */
    protected TravelAgency() {
    }

    public TravelAgency(String name) {
        super(name);
    }

    @Override
    protected String nameLabel() {
        return "Nazwa biura";
    }

    @Override
    protected int nameMaxLength() {
        return NAME_MAX_LENGTH;
    }
}

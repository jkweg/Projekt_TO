package pl.agh.to.biuropodrozy.agency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.TextRules;

/**
 * Biuro podróży, które zawiera umowy z klientami.
 * Jedno biuro może mieć wiele umów; umowa zawsze wskazuje dokładnie jedno biuro.
 */
@Entity
@Table(name = "travel_agency")
public class TravelAgency {

    public static final int NAME_MAX_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    /** Wymagany przez JPA. */
    protected TravelAgency() {
    }

    public TravelAgency(String name) {
        this.name = validName(name);
    }

    public void rename(String newName) {
        this.name = validName(newName);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    private static String validName(String name) {
        return TextRules.requireText(name, "Nazwa biura", NAME_MAX_LENGTH);
    }

    @Override
    public String toString() {
        return "TravelAgency[id=" + id + ", name=" + name + "]";
    }
}

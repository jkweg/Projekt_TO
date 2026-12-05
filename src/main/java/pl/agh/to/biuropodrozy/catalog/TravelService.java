package pl.agh.to.biuropodrozy.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.TextRules;

/**
 * Usługa z katalogu biura, np. nocleg, wejście na fitness lub wycieczka.
 * Istnieje niezależnie od umów i cennika: może być w katalogu, zanim dostanie cenę
 * i zanim ktokolwiek ją zamówi.
 */
@Entity
@Table(name = "travel_service")
public class TravelService {

    public static final int NAME_MAX_LENGTH = 150;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = NAME_MAX_LENGTH)
    private String name;

    /** Wymagany przez JPA. */
    protected TravelService() {
    }

    public TravelService(String name) {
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
        return TextRules.requireText(name, "Nazwa usługi", NAME_MAX_LENGTH);
    }

    @Override
    public String toString() {
        return "TravelService[id=" + id + ", name=" + name + "]";
    }
}

package pl.agh.to.biuropodrozy.common;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * Wspólna część encji opisanych samą nazwą: biura podróży i usługi z katalogu.
 *
 * <p>Każda podklasa ma własną tabelę. Etykietę pola w komunikatach i maksymalną długość nazwy
 * podaje podklasa, a ograniczenia kolumny {@code name} ustawia przez {@code @AttributeOverride}.
 * Nazwa jest zawsze sprawdzana przed zmianą, więc błędna wartość nie zmienia obiektu.
 */
@MappedSuperclass
public abstract class NamedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Wymagany przez JPA. */
    protected NamedEntity() {
    }

    protected NamedEntity(String name) {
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

    /**
     * Nazwa pola w komunikatach walidacji, np. „Nazwa biura”. Metoda jest wołana z konstruktora
     * tej klasy, zanim pola podklasy zostaną zainicjowane, dlatego podklasa zwraca stałą.
     */
    protected abstract String nameLabel();

    /**
     * Maksymalna długość nazwy, zgodna z długością kolumny {@code name} podklasy. Wołana z konstruktora
     * tej klasy, zanim pola podklasy zostaną zainicjowane, dlatego podklasa zwraca stałą.
     */
    protected abstract int nameMaxLength();

    private String validName(String candidate) {
        return TextRules.requireText(candidate, nameLabel(), nameMaxLength());
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[id=" + id + ", name=" + name + "]";
    }
}

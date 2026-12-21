package pl.agh.to.biuropodrozy.provider;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import pl.agh.to.biuropodrozy.common.NamedEntity;

/**
 * Wykonawca usług: firma lub podmiot, który faktycznie realizuje usługę z katalogu
 * (linia lotnicza, hotel, restauracja, SPA, ubezpieczyciel, wypożyczalnia aut, lokalna firma wycieczkowa).
 *
 * <p>Dziedziczy identyfikator, nazwę i metodę {@code rename} po {@link NamedEntity}, tak jak biuro
 * podróży i usługa. Rodzaj wykonawcy decyduje o tym, jakie kategorie usług może on realizować
 * i czy jest firmą zewnętrzną.
 */
@Entity
@Table(name = "service_provider")
@AttributeOverride(name = "name",
        column = @Column(name = "name", nullable = false, length = ServiceProvider.NAME_MAX_LENGTH))
public class ServiceProvider extends NamedEntity {

    public static final int NAME_MAX_LENGTH = 150;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false, length = 30)
    private ProviderType type;

    /** Wymagany przez JPA. */
    protected ServiceProvider() {
    }

    public ServiceProvider(String name, ProviderType type) {
        super(name);
        this.type = requiredType(type);
    }

    public void changeType(ProviderType newType) {
        this.type = requiredType(newType);
    }

    public ProviderType getType() {
        return type;
    }

    /** Czy wykonawca jest firmą zewnętrzną już ze względu na swój rodzaj. */
    public boolean isExternal() {
        return type.isExternal();
    }

    @Override
    protected String nameLabel() {
        return "Nazwa wykonawcy";
    }

    @Override
    protected int nameMaxLength() {
        return NAME_MAX_LENGTH;
    }

    private static ProviderType requiredType(ProviderType type) {
        if (type == null) {
            throw new IllegalArgumentException("Pole „Rodzaj wykonawcy” jest wymagane.");
        }
        return type;
    }
}

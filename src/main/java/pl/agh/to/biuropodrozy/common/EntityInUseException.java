package pl.agh.to.biuropodrozy.common;

import java.util.List;

/**
 * Zgłaszany przy próbie usunięcia rekordu, na który wskazują inne rekordy (biuro, osoba, usługa w umowach,
 * wykonawca w usługach). Komunikat wymienia numery umów lub nazwy usług, które trzeba najpierw zmienić.
 */
public class EntityInUseException extends RuntimeException {

    public EntityInUseException(String what, List<String> contractNumbers) {
        super("Nie można usunąć: " + what + " występuje w umowach: "
                + String.join(", ", contractNumbers) + ". Najpierw zmień lub usuń te umowy.");
    }

    private EntityInUseException(String message) {
        super(message);
    }

    /** Rekord, który jest przypisany do usług z katalogu (np. wykonawca), więc nie można go usunąć. */
    public static EntityInUseException usedByServices(String what, List<String> serviceNames) {
        return new EntityInUseException("Nie można usunąć: " + what + " realizuje usługi: "
                + String.join(", ", serviceNames) + ". Najpierw przypisz tym usługom innego wykonawcę "
                + "lub usuń te usługi.");
    }
}

package pl.agh.to.biuropodrozy.common;

import java.util.List;

/**
 * Zgłaszany przy próbie usunięcia rekordu, na który wskazują umowy (biuro, osoba, usługa).
 * Komunikat wymienia numery umów, które trzeba najpierw zmienić lub usunąć.
 */
public class EntityInUseException extends RuntimeException {

    public EntityInUseException(String what, List<String> contractNumbers) {
        super("Nie można usunąć: " + what + " występuje w umowach: "
                + String.join(", ", contractNumbers) + ". Najpierw zmień lub usuń te umowy.");
    }
}

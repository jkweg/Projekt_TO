package pl.agh.to.biuropodrozy.common;

/**
 * Zgłaszany, gdy operacja wskazuje rekord, którego nie ma w bazie (np. usunięte biuro).
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String what, Object id) {
        super(what + " o identyfikatorze " + id + " nie istnieje.");
    }
}

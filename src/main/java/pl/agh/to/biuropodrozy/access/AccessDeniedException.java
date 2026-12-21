package pl.agh.to.biuropodrozy.access;

/** Zgłaszany, gdy bieżący użytkownik nie ma prawa do żądanej strony lub operacji. */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}

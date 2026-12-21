package pl.agh.to.biuropodrozy.common;

/**
 * Wspólne reguły dla pól tekstowych modelu (nazwy, imiona, miejsca).
 * Wartość jest zapisywana bez skrajnych spacji, a po ich usunięciu musi zawierać treść.
 */
public final class TextRules {

    private TextRules() {
    }

    /**
     * Zwraca wartość bez skrajnych spacji.
     *
     * @param value     wartość wprowadzona przez użytkownika
     * @param label     nazwa pola używana w komunikacie błędu, np. "Nazwa biura"
     * @param maxLength maksymalna długość zapisywana w bazie
     * @throws IllegalArgumentException gdy wartość jest pusta lub za długa
     */
    public static String requireText(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Pole „" + label + "” jest wymagane.");
        }
        String stripped = value.strip();
        if (stripped.length() > maxLength) {
            throw new IllegalArgumentException(
                    "Pole „" + label + "” może mieć najwyżej " + maxLength + " znaków.");
        }
        return stripped;
    }

    /**
     * Zwraca wartość bez skrajnych spacji albo {@code null}, gdy pole zostało puste (pole opcjonalne).
     *
     * @throws IllegalArgumentException gdy wartość jest za długa
     */
    public static String optionalText(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return requireText(value, label, maxLength);
    }
}

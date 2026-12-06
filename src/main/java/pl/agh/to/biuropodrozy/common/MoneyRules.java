package pl.agh.to.biuropodrozy.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Reguły kwot w PLN. Kwoty są liczone w {@link BigDecimal}, aby uniknąć błędów zaokrągleń
 * typu double, i przechowywane w bazie jako DECIMAL(12, 2), czyli z dokładnością do grosza.
 */
public final class MoneyRules {

    public static final int PRECISION = 12;
    public static final int SCALE = 2;

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");

    private MoneyRules() {
    }

    /**
     * Sprawdza kwotę i zwraca ją z dokładnością do grosza (np. 50 → 50.00).
     *
     * @param amount kwota wprowadzona przez użytkownika
     * @param label  nazwa pola używana w komunikacie błędu, np. "Cena"
     * @throws IllegalArgumentException gdy kwota jest pusta, ujemna, ma ułamek mniejszy niż grosz
     *                                  albo przekracza zakres kolumny w bazie
     */
    public static BigDecimal requireNonNegativeAmount(BigDecimal amount, String label) {
        if (amount == null) {
            throw new IllegalArgumentException("Pole „" + label + "” jest wymagane.");
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Pole „" + label + "” nie może być ujemne.");
        }
        if (amount.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException(
                    "Pole „" + label + "” może mieć najwyżej " + SCALE + " miejsca po przecinku.");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Pole „" + label + "” przekracza dopuszczalną kwotę.");
        }
        // Skala jest dopasowywana bez zaokrąglania; UNNECESSARY wyklucza ciche obcięcie groszy.
        return amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }
}

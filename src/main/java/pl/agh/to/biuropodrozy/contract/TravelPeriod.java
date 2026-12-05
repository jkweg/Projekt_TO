package pl.agh.to.biuropodrozy.contract;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Termin wyjazdu: data rozpoczęcia i zakończenia (włącznie).
 * Wyjazd jednodniowy ma obie daty równe; koniec przed początkiem jest niedozwolony.
 */
public record TravelPeriod(LocalDate startDate, LocalDate endDate) {

    public TravelPeriod {
        if (startDate == null) {
            throw new IllegalArgumentException("Pole „Data rozpoczęcia” jest wymagane.");
        }
        if (endDate == null) {
            throw new IllegalArgumentException("Pole „Data zakończenia” jest wymagane.");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "Data zakończenia nie może być wcześniejsza niż data rozpoczęcia.");
        }
    }

    /** Liczba dni wyjazdu łącznie z dniem wyjazdu i powrotu. */
    public long days() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }
}

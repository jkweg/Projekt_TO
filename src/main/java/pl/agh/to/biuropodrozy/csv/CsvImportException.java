package pl.agh.to.biuropodrozy.csv;

import java.util.List;

/**
 * Plik CSV nie nadaje się do importu. Lista błędów podaje numer wiersza pliku, rodzaj rekordu i przyczynę,
 * np. „Wiersz 4 (PERSON): brak wartości w kolumnie „last_name”.”. Dane w bazie nie są zmieniane.
 */
public class CsvImportException extends RuntimeException {

    private final List<String> errors;

    public CsvImportException(List<String> errors) {
        super("Plik CSV zawiera błędy (" + errors.size() + "): " + String.join(" ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> getErrors() {
        return errors;
    }
}

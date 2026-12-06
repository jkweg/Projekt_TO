package pl.agh.to.biuropodrozy.csv;

/**
 * Liczba rekordów w poprawnym pliku: pokazywana przed potwierdzeniem importu i po jego wykonaniu.
 */
public record ImportSummary(int agencies, int people, int services, int prices,
                            int contracts, int companions, int items) {

    /** Łączna liczba rekordów w pliku. */
    public int total() {
        return agencies + people + services + prices + contracts + companions + items;
    }

    public boolean isEmpty() {
        return total() == 0;
    }

    public String describe() {
        return "biura: " + agencies + ", osoby: " + people + ", usługi: " + services
                + ", ceny: " + prices + ", umowy: " + contracts
                + ", osoby towarzyszące w umowach: " + companions + ", pozycje umów: " + items;
    }
}

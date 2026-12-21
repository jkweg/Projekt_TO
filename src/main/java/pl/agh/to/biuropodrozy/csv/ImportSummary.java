package pl.agh.to.biuropodrozy.csv;

/**
 * Liczba rekordów w poprawnym pliku: pokazywana przed potwierdzeniem importu i po jego wykonaniu.
 * Wykonawcy i wpłaty pochodzą z m2; plik w formacie m1 ma ich zero.
 */
public record ImportSummary(int agencies, int people, int services, int prices,
                            int contracts, int companions, int items, int providers, int payments) {

    /** Podsumowanie pliku w kształcie z m1 (bez wykonawców i wpłat). */
    public ImportSummary(int agencies, int people, int services, int prices,
                         int contracts, int companions, int items) {
        this(agencies, people, services, prices, contracts, companions, items, 0, 0);
    }

    /** Łączna liczba rekordów w pliku. */
    public int total() {
        return agencies + people + services + prices + contracts + companions + items + providers + payments;
    }

    public boolean isEmpty() {
        return total() == 0;
    }

    public String describe() {
        String text = "biura: " + agencies + ", osoby: " + people + ", usługi: " + services
                + ", ceny: " + prices + ", umowy: " + contracts
                + ", osoby towarzyszące w umowach: " + companions + ", pozycje umów: " + items;
        if (providers > 0) {
            text += ", wykonawcy: " + providers;
        }
        if (payments > 0) {
            text += ", wpłaty: " + payments;
        }
        return text;
    }
}

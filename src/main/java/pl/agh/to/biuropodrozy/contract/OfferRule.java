package pl.agh.to.biuropodrozy.contract;

/**
 * Reguła jednej komórki tabeli opcji wypoczynku: co wolno zrobić z usługą danej kategorii
 * w danej formie wypoczynku.
 *
 * <ul>
 *   <li>{@link Kind#INCLUDED} („+” w tabeli): usługa jest w cenie, nie można jej doliczyć jako płatnej;</li>
 *   <li>{@link Kind#INCLUDED_PER_DAY}: w cenie jest {@code perPersonPerDay} sztuk na osobę na dzień
 *       (np. 2 przekąski dziennie), każda następna jest dodatkowo płatna;</li>
 *   <li>{@link Kind#PAID} („Płatne”): usługa jest dostępna za dopłatą, nigdy w cenie;</li>
 *   <li>{@link Kind#ORDERABLE} („Można zamówić”): usługa jest zamawiana osobno i płatna;</li>
 *   <li>{@link Kind#NOT_APPLICABLE} („-”): usługa nie występuje w tej formie wypoczynku.</li>
 * </ul>
 *
 * <p>Płatne i zamawiane usługi rozlicza się jednakowo (dodatkowo płatna pozycja umowy); różnią się
 * opisem dla użytkownika i tym, że w dynamicznym pakietowaniu wszystko jest zamawiane.
 */
public record OfferRule(Kind kind, int perPersonPerDay) {

    public enum Kind {
        INCLUDED("W cenie"),
        INCLUDED_PER_DAY("W cenie w limicie"),
        PAID("Płatne"),
        ORDERABLE("Można zamówić"),
        NOT_APPLICABLE("Niedostępne");

        private final String displayName;

        Kind(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }

    public OfferRule {
        if (kind == null) {
            throw new IllegalArgumentException("Rodzaj reguły oferty jest wymagany.");
        }
        if (kind == Kind.INCLUDED_PER_DAY && perPersonPerDay < 1) {
            throw new IllegalArgumentException("Limit w cenie musi wynosić co najmniej 1 na osobę dziennie.");
        }
        if (kind != Kind.INCLUDED_PER_DAY && perPersonPerDay != 0) {
            throw new IllegalArgumentException("Limit dzienny dotyczy tylko reguły „w cenie w limicie”.");
        }
    }

    public static OfferRule included() {
        return new OfferRule(Kind.INCLUDED, 0);
    }

    public static OfferRule includedPerDay(int perPersonPerDay) {
        return new OfferRule(Kind.INCLUDED_PER_DAY, perPersonPerDay);
    }

    public static OfferRule paid() {
        return new OfferRule(Kind.PAID, 0);
    }

    public static OfferRule orderable() {
        return new OfferRule(Kind.ORDERABLE, 0);
    }

    public static OfferRule notApplicable() {
        return new OfferRule(Kind.NOT_APPLICABLE, 0);
    }

    /** Czy usługa w ogóle występuje w tej formie wypoczynku. */
    public boolean isAvailable() {
        return kind != Kind.NOT_APPLICABLE;
    }

    /** Czy pozycja z takim rozliczeniem jest zgodna z regułą (limit dzienny sprawdza się osobno). */
    public boolean allows(ItemCharge charge) {
        return switch (kind) {
            case INCLUDED -> charge == ItemCharge.INCLUDED;
            case INCLUDED_PER_DAY -> true;
            case PAID, ORDERABLE -> charge == ItemCharge.EXTRA;
            case NOT_APPLICABLE -> false;
        };
    }

    /** Czy reguła ogranicza liczbę sztuk w cenie. */
    public boolean hasIncludedLimit() {
        return kind == Kind.INCLUDED_PER_DAY;
    }

    /**
     * Ile sztuk może być w cenie dla danej liczby dni i uczestników (klient wraz z towarzyszami).
     * Dla reguły bez limitu dziennego zwraca {@link Integer#MAX_VALUE} przy „w cenie” i 0 w pozostałych przypadkach.
     */
    public int includedLimit(long days, int participants) {
        if (kind == Kind.INCLUDED) {
            return Integer.MAX_VALUE;
        }
        if (kind != Kind.INCLUDED_PER_DAY) {
            return 0;
        }
        long limit = (long) perPersonPerDay * days * participants;
        return (int) Math.min(limit, Integer.MAX_VALUE);
    }

    /** Opis reguły dla użytkownika, np. „2 dziennie na osobę w cenie, każda następna płatna”. */
    public String description() {
        return switch (kind) {
            case INCLUDED_PER_DAY -> perPersonPerDay + " dziennie na osobę w cenie, każda następna płatna";
            default -> kind.displayName();
        };
    }
}

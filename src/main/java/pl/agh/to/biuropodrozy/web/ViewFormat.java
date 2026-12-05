package pl.agh.to.biuropodrozy.web;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Formatowanie wartości w widokach, np. {@code ${@fmt.money(contract.totalAmount())}}.
 * Kwoty mają postać „2 500,00 zł” (separator tysięcy to twarda spacja), daty „10.07.2027”.
 */
@Component("fmt")
public class ViewFormat {

    private static final char NO_BREAK_SPACE = ' ';
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public String money(BigDecimal amount) {
        if (amount == null) {
            return "";
        }
        return amountFormat().format(amount) + NO_BREAK_SPACE + "zł";
    }

    public String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    /** Termin wyjazdu z liczbą dni łącznie z dniem wyjazdu i powrotu, np. „10.07.2027 – 17.07.2027 (8 dni)”. */
    public String period(LocalDate startDate, LocalDate endDate) {
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        return date(startDate) + " – " + date(endDate) + " (" + days + (days == 1 ? " dzień)" : " dni)");
    }

    /** DecimalFormat nie jest bezpieczny wątkowo, więc każde wywołanie dostaje własny obiekt. */
    private static DecimalFormat amountFormat() {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.of("pl", "PL"));
        symbols.setGroupingSeparator(NO_BREAK_SPACE);
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0.00", symbols);
        return format;
    }
}

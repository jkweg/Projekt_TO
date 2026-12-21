package pl.agh.to.biuropodrozy.csv;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;

/**
 * Format pliku wymiany danych: jeden plik CSV (UTF-8, przecinek, cudzysłowy wg RFC 4180)
 * ze wspólnym nagłówkiem. Kolumna {@code record_type} mówi, czym jest wiersz, a każdy rodzaj
 * rekordu wypełnia tylko swoje kolumny; pozostałe są puste.
 *
 * <p>Identyfikatory w pliku ({@code id}, {@code agency_id}, ...) służą wyłącznie do odtworzenia
 * powiązań między rekordami. Przy imporcie baza nadaje nowe identyfikatory.
 *
 * <p>Rekordy są zapisywane w kolejności {@link RecordType}: obiekt wskazywany pojawia się
 * w pliku przed obiektem, który go wskazuje.
 *
 * <p>Format m2 rozszerza format m1 o rekordy PROVIDER (wykonawcy) i PAYMENT (wpłaty) oraz o kolumny
 * na końcu nagłówka (kategoria i wykonawca usługi, portfel pasażera umowy, dane wpłaty).
 */
public final class CsvLayout {

    /** Znacznik kolejności bajtów UTF-8: dzięki niemu Excel poprawnie pokazuje polskie znaki. */
    public static final char BOM = '﻿';

    /** Kolumny pliku w kolejności nagłówka. */
    public enum Column {
        RECORD_TYPE("record_type"),
        ID("id"),
        NAME("name"),
        FIRST_NAME("first_name"),
        LAST_NAME("last_name"),
        SERVICE_ID("service_id"),
        UNIT_PRICE("unit_price"),
        CONTRACT_NUMBER("contract_number"),
        AGENCY_ID("agency_id"),
        CLIENT_ID("client_id"),
        HOLIDAY_TYPE("holiday_type"),
        START_DATE("start_date"),
        END_DATE("end_date"),
        PLACE("place"),
        BASE_PRICE("base_price"),
        CONTRACT_ID("contract_id"),
        PERSON_ID("person_id"),
        SERVICE_NAME("service_name"),
        AGREED_UNIT_PRICE("agreed_unit_price"),
        QUANTITY("quantity"),
        CHARGE("charge"),
        // Kolumny dodane w m2, na końcu nagłówka, aby plik z m1 był prefiksem nagłówka m2.
        PROVIDER_ID("provider_id"),
        PROVIDER_TYPE("provider_type"),
        CATEGORY("category"),
        PASSENGER_WALLET("passenger_wallet"),
        AMOUNT("amount"),
        PAID_ON("paid_on"),
        DESCRIPTION("description");

        private final String header;

        Column(String header) {
            this.header = header;
        }

        public String header() {
            return header;
        }
    }

    /**
     * Rodzaje rekordów i kolumny, które wypełniają. Cena bieżąca (PRICE.unit_price) i cena
     * uzgodniona w umowie (ITEM.agreed_unit_price) są w osobnych kolumnach, bo mogą się różnić.
     *
     * <p>Kolumny wymagane muszą mieć wartość w każdym wierszu danego rodzaju; kolumny opcjonalne
     * (m2) mogą być puste, a w pliku w formacie m1 w ogóle ich nie ma.
     */
    public enum RecordType {
        AGENCY(required(Column.ID, Column.NAME)),
        PERSON(required(Column.ID, Column.FIRST_NAME, Column.LAST_NAME)),
        PROVIDER(required(Column.ID, Column.NAME, Column.PROVIDER_TYPE)),
        SERVICE(required(Column.ID, Column.NAME), Column.CATEGORY, Column.PROVIDER_ID),
        PRICE(required(Column.ID, Column.SERVICE_ID, Column.UNIT_PRICE)),
        CONTRACT(required(Column.ID, Column.CONTRACT_NUMBER, Column.AGENCY_ID, Column.CLIENT_ID,
                Column.HOLIDAY_TYPE, Column.START_DATE, Column.END_DATE, Column.PLACE, Column.BASE_PRICE),
                Column.PASSENGER_WALLET),
        COMPANION(required(Column.CONTRACT_ID, Column.PERSON_ID)),
        ITEM(required(Column.ID, Column.CONTRACT_ID, Column.SERVICE_ID, Column.SERVICE_NAME,
                Column.AGREED_UNIT_PRICE, Column.QUANTITY, Column.CHARGE)),
        PAYMENT(required(Column.ID, Column.CONTRACT_ID, Column.AMOUNT, Column.PAID_ON), Column.DESCRIPTION);

        private final List<Column> columns;
        private final List<Column> optionalColumns;

        RecordType(List<Column> columns, Column... optionalColumns) {
            this.columns = columns;
            this.optionalColumns = List.of(optionalColumns);
        }

        private static List<Column> required(Column... columns) {
            return List.of(columns);
        }

        /** Kolumny wymagane przez ten rodzaj rekordu. */
        public List<Column> columns() {
            return columns;
        }

        /** Kolumny opcjonalne: mogą być puste, a w pliku w formacie m1 nie występują. */
        public List<Column> optionalColumns() {
            return optionalColumns;
        }
    }

    public static final String[] HEADER = Arrays.stream(Column.values()).map(Column::header).toArray(String[]::new);

    /**
     * Nagłówek pliku w formacie m1 (do kolumny {@code charge}). Import nadal go przyjmuje:
     * kolumn dodanych w m2 jest wtedy brak, a odpowiadające im dane są puste.
     */
    public static final String[] LEGACY_HEADER = Arrays.copyOf(HEADER, Column.CHARGE.ordinal() + 1);

    /** Format zapisu: nagłówek, przecinek, cudzysłowy tylko tam, gdzie są potrzebne, końce linii CRLF. */
    public static final CSVFormat WRITE_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader(HEADER)
            .get();

    private CsvLayout() {
    }

    /**
     * Pusty wiersz rekordu danego typu do wypełnienia przez {@link Row#set}.
     */
    public static Row row(RecordType type) {
        return new Row(type);
    }

    /** Wiersz pliku budowany kolumna po kolumnie; kolumny nieużywane zostają puste. */
    public static final class Row {

        private final Map<Column, String> values = new EnumMap<>(Column.class);

        private Row(RecordType type) {
            values.put(Column.RECORD_TYPE, type.name());
        }

        /**
         * Ustawia wartość kolumny. Kwoty są zapisywane z kropką i bez notacji wykładniczej
         * (np. 2400.00), daty w formacie ISO (np. 2027-07-10), typy wyliczeniowe nazwą stałej.
         */
        public Row set(Column column, Object value) {
            String text;
            if (value == null) {
                text = "";
            } else if (value instanceof BigDecimal amount) {
                text = amount.toPlainString();
            } else if (value instanceof Enum<?> constant) {
                text = constant.name();
            } else {
                text = value.toString();
            }
            values.put(column, text);
            return this;
        }

        /** Wartości w kolejności nagłówka. */
        public List<String> values() {
            return Arrays.stream(Column.values()).map(column -> values.getOrDefault(column, "")).toList();
        }
    }
}

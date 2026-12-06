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
        CHARGE("charge");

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
     */
    public enum RecordType {
        AGENCY(Column.ID, Column.NAME),
        PERSON(Column.ID, Column.FIRST_NAME, Column.LAST_NAME),
        SERVICE(Column.ID, Column.NAME),
        PRICE(Column.ID, Column.SERVICE_ID, Column.UNIT_PRICE),
        CONTRACT(Column.ID, Column.CONTRACT_NUMBER, Column.AGENCY_ID, Column.CLIENT_ID, Column.HOLIDAY_TYPE,
                Column.START_DATE, Column.END_DATE, Column.PLACE, Column.BASE_PRICE),
        COMPANION(Column.CONTRACT_ID, Column.PERSON_ID),
        ITEM(Column.ID, Column.CONTRACT_ID, Column.SERVICE_ID, Column.SERVICE_NAME, Column.AGREED_UNIT_PRICE,
                Column.QUANTITY, Column.CHARGE);

        private final List<Column> columns;

        RecordType(Column... columns) {
            this.columns = List.of(columns);
        }

        /** Kolumny wypełniane przez ten rodzaj rekordu (wszystkie są wymagane). */
        public List<Column> columns() {
            return columns;
        }
    }

    public static final String[] HEADER = Arrays.stream(Column.values()).map(Column::header).toArray(String[]::new);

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

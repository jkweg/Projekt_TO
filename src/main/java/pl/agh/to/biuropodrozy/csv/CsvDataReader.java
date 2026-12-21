package pl.agh.to.biuropodrozy.csv;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.contract.TravelPeriod;
import pl.agh.to.biuropodrozy.csv.CsvLayout.Column;
import pl.agh.to.biuropodrozy.csv.CsvLayout.RecordType;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/**
 * Odczytuje i sprawdza plik CSV w formacie {@link CsvLayout}, nie dotykając bazy.
 *
 * <p>Sprawdzane są: nagłówek, rodzaje rekordów, pola wymagane, liczby, kwoty, daty, wartości
 * wyliczeniowe, powtórzone identyfikatory, numery umów i nazwy usług, istnienie wskazanych
 * rekordów oraz reguły modelu (np. klient nie może być osobą towarzyszącą). Rekordy są
 * przetwarzane według rodzaju, więc ich kolejność w pliku nie ma znaczenia.
 *
 * <p>Plik w formacie m2 ma nagłówek {@link CsvLayout#HEADER}; przyjmowany jest także nagłówek z m1
 * ({@link CsvLayout#LEGACY_HEADER}), a brakujące kolumny są traktowane jak puste. Po wczytaniu
 * wszystkich rekordów każda umowa jest sprawdzana względem oferty jej formy wypoczynku
 * ({@link TravelContract#checkOffer()}), tak samo jak przy zawieraniu umowy w aplikacji.
 *
 * <p>Wynikiem jest komplet nowych obiektów z odtworzonymi powiązaniami albo
 * {@link CsvImportException} z listą wszystkich znalezionych błędów.
 */
public final class CsvDataReader {

    static final int MAX_ERRORS = 50;

    /**
     * Puste linie nie są pomijane przez parser, tylko w {@link #readLines}: dzięki temu licznik linii
     * parsera obejmuje także je i numer wiersza w komunikacie zgadza się z plikiem.
     */
    private static final CSVFormat READ_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(false)
            .get();

    /** Wiersz pliku z numerem linii, w której się zaczyna (nagłówek to linia 1). */
    private record Line(int number, RecordType type, CSVRecord record) {

        /** Wartość kolumny; kolumna nieobecna w pliku (format m1) ma wartość pustą. */
        String get(Column column) {
            return record.isMapped(column.header()) ? record.get(column.header()) : "";
        }
    }

    private final List<String> errors = new ArrayList<>();
    private boolean errorsTruncated;

    private final Map<Long, TravelAgency> agencies = new LinkedHashMap<>();
    private final Map<Long, Person> people = new LinkedHashMap<>();
    private int headerSize = CsvLayout.HEADER.length;
    private final Map<Long, ServiceProvider> providers = new LinkedHashMap<>();
    private final Map<Long, TravelService> services = new LinkedHashMap<>();
    private final Map<Long, PriceListEntry> prices = new LinkedHashMap<>();
    private final Map<Long, TravelContract> contracts = new LinkedHashMap<>();
    private final Map<Long, Integer> contractLines = new LinkedHashMap<>();
    private final Set<Long> itemIds = new HashSet<>();
    private final Set<Long> paymentIds = new HashSet<>();
    private final Set<String> providerNames = new HashSet<>();
    private final Set<Long> pricedServiceIds = new HashSet<>();
    private final Set<String> serviceNames = new HashSet<>();
    private final Set<String> contractNumbers = new HashSet<>();

    private CsvDataReader() {
    }

    /**
     * Odczytuje cały plik.
     *
     * @param content zawartość pliku (z BOM UTF-8 lub bez)
     * @throws CsvImportException gdy plik zawiera jakikolwiek błąd
     */
    public static ImportedData read(String content) {
        return new CsvDataReader().parse(content);
    }

    private ImportedData parse(String content) {
        Map<RecordType, List<Line>> lines = readLines(content);

        forEach(lines, RecordType.AGENCY, this::readAgency);
        forEach(lines, RecordType.PERSON, this::readPerson);
        forEach(lines, RecordType.PROVIDER, this::readProvider);
        forEach(lines, RecordType.SERVICE, this::readService);
        forEach(lines, RecordType.PRICE, this::readPrice);
        forEach(lines, RecordType.CONTRACT, this::readContract);
        forEach(lines, RecordType.COMPANION, this::readCompanion);
        forEach(lines, RecordType.ITEM, this::readItem);
        forEach(lines, RecordType.PAYMENT, this::readPayment);
        if (errors.isEmpty()) {
            checkOffers();
        }

        if (!errors.isEmpty()) {
            if (errorsTruncated) {
                errors.add("Pokazano pierwsze " + MAX_ERRORS + " błędów.");
            }
            throw new CsvImportException(errors);
        }
        return new ImportedData(List.copyOf(agencies.values()), List.copyOf(people.values()),
                List.copyOf(providers.values()), List.copyOf(services.values()), List.copyOf(prices.values()),
                List.copyOf(contracts.values()));
    }

    // --- Budowa pliku: nagłówek, kolumny, rodzaje rekordów ---

    private Map<RecordType, List<Line>> readLines(String content) {
        String text = content == null ? "" : content;
        if (!text.isEmpty() && text.charAt(0) == CsvLayout.BOM) {
            text = text.substring(1);
        }
        if (text.isBlank()) {
            throw new CsvImportException(List.of("Plik jest pusty: brak nagłówka i danych."));
        }
        Map<RecordType, List<Line>> lines = new EnumMap<>(RecordType.class);
        try (CSVParser parser = CSVParser.parse(text, READ_FORMAT)) {
            List<String> header = parser.getHeaderNames();
            if (!header.equals(List.of(CsvLayout.HEADER)) && !header.equals(List.of(CsvLayout.LEGACY_HEADER))) {
                throw new CsvImportException(List.of("Nagłówek pliku nie zgadza się z formatem. Oczekiwano: "
                        + String.join(",", CsvLayout.HEADER) + "."));
            }
            headerSize = header.size();
            long previousEnd = parser.getCurrentLineNumber();
            for (CSVRecord record : parser) {
                int lineNumber = (int) previousEnd + 1;
                previousEnd = parser.getCurrentLineNumber();
                if (isBlankLine(record)) {
                    continue;
                }
                classify(record, lineNumber, lines);
            }
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException e) {
            throw new CsvImportException(List.of("Plik CSV ma niepoprawną budowę (np. niezamknięty cudzysłów): "
                    + e.getMessage()));
        }
        if (!errors.isEmpty()) {
            throw new CsvImportException(errors);
        }
        return lines;
    }

    private static boolean isBlankLine(CSVRecord record) {
        return record.size() == 1 && record.get(0).isBlank();
    }

    private void classify(CSVRecord record, int lineNumber, Map<RecordType, List<Line>> lines) {
        if (!record.isConsistent()) {
            error(lineNumber, null, "liczba kolumn " + record.size() + " zamiast " + headerSize + ".");
            return;
        }
        String typeName = record.get(Column.RECORD_TYPE.header()).strip();
        RecordType type;
        try {
            type = RecordType.valueOf(typeName);
        } catch (IllegalArgumentException e) {
            error(lineNumber, null, "nieznany rodzaj rekordu „" + typeName + "” (dozwolone: "
                    + Arrays.stream(RecordType.values()).map(Enum::name).collect(Collectors.joining(", ")) + ").");
            return;
        }
        lines.computeIfAbsent(type, key -> new ArrayList<>()).add(new Line(lineNumber, type, record));
    }

    private void forEach(Map<RecordType, List<Line>> lines, RecordType type, Consumer<Line> reader) {
        for (Line line : lines.getOrDefault(type, List.of())) {
            try {
                reader.accept(line);
            } catch (IllegalArgumentException e) {
                error(line.number(), type, e.getMessage());
            }
        }
    }

    // --- Rekordy ---

    private void readAgency(Line line) {
        Long id = newId(line, agencies.keySet());
        agencies.put(id, new TravelAgency(text(line, Column.NAME)));
    }

    private void readPerson(Line line) {
        Long id = newId(line, people.keySet());
        people.put(id, new Person(text(line, Column.FIRST_NAME), text(line, Column.LAST_NAME)));
    }

    private void readProvider(Line line) {
        Long id = newId(line, providers.keySet());
        ServiceProvider provider = new ServiceProvider(text(line, Column.NAME),
                enumValue(line, Column.PROVIDER_TYPE, ProviderType.class));
        if (!providerNames.add(provider.getName().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("wykonawca o nazwie „" + provider.getName()
                    + "” występuje w pliku więcej niż raz.");
        }
        providers.put(id, provider);
    }

    private void readService(Line line) {
        Long id = newId(line, services.keySet());
        TravelService service = new TravelService(text(line, Column.NAME));
        if (!serviceNames.add(service.getName().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("usługa o nazwie „" + service.getName()
                    + "” występuje w pliku więcej niż raz.");
        }
        // Kategoria i wykonawca (m2) są opcjonalne i występują razem; reguły sprawdza TravelService.
        if (!isBlank(line, Column.CATEGORY) || !isBlank(line, Column.PROVIDER_ID)) {
            ServiceCategory category = isBlank(line, Column.CATEGORY)
                    ? null : enumValue(line, Column.CATEGORY, ServiceCategory.class);
            ServiceProvider provider = isBlank(line, Column.PROVIDER_ID)
                    ? null : reference(providers, id(line, Column.PROVIDER_ID), Column.PROVIDER_ID,
                    RecordType.PROVIDER);
            service.classify(category, provider);
        }
        services.put(id, service);
    }

    private void readPrice(Line line) {
        Long id = newId(line, prices.keySet());
        Long serviceId = id(line, Column.SERVICE_ID);
        TravelService service = reference(services, serviceId, Column.SERVICE_ID, RecordType.SERVICE);
        PriceListEntry entry = new PriceListEntry(service, amount(line, Column.UNIT_PRICE));
        if (!pricedServiceIds.add(serviceId)) {
            throw new IllegalArgumentException("usługa „" + service.getName() + "” ma w pliku więcej niż jedną cenę.");
        }
        prices.put(id, entry);
    }

    private void readContract(Line line) {
        Long id = newId(line, contracts.keySet());
        TravelAgency agency = reference(agencies, id(line, Column.AGENCY_ID), Column.AGENCY_ID, RecordType.AGENCY);
        Person client = reference(people, id(line, Column.CLIENT_ID), Column.CLIENT_ID, RecordType.PERSON);
        TravelContract contract = new TravelContract(
                text(line, Column.CONTRACT_NUMBER),
                agency,
                client,
                enumValue(line, Column.HOLIDAY_TYPE, HolidayType.class),
                new TravelPeriod(date(line, Column.START_DATE), date(line, Column.END_DATE)),
                text(line, Column.PLACE),
                amount(line, Column.BASE_PRICE));
        if (!isBlank(line, Column.PASSENGER_WALLET)) {
            contract.changePassengerWallet(amount(line, Column.PASSENGER_WALLET));
        }
        if (!contractNumbers.add(contract.getNumber().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("numer umowy „" + contract.getNumber()
                    + "” występuje w pliku więcej niż raz.");
        }
        contracts.put(id, contract);
        contractLines.put(id, line.number());
    }

    private void readCompanion(Line line) {
        TravelContract contract = reference(contracts, id(line, Column.CONTRACT_ID), Column.CONTRACT_ID,
                RecordType.CONTRACT);
        Person person = reference(people, id(line, Column.PERSON_ID), Column.PERSON_ID, RecordType.PERSON);
        contract.addCompanion(person);
    }

    private void readItem(Line line) {
        Long id = newId(line, itemIds);
        TravelContract contract = reference(contracts, id(line, Column.CONTRACT_ID), Column.CONTRACT_ID,
                RecordType.CONTRACT);
        TravelService service = reference(services, id(line, Column.SERVICE_ID), Column.SERVICE_ID,
                RecordType.SERVICE);
        contract.restoreItem(service,
                text(line, Column.SERVICE_NAME),
                amount(line, Column.AGREED_UNIT_PRICE),
                integer(line, Column.QUANTITY),
                enumValue(line, Column.CHARGE, ItemCharge.class));
        itemIds.add(id);
    }

    private void readPayment(Line line) {
        Long id = newId(line, paymentIds);
        TravelContract contract = reference(contracts, id(line, Column.CONTRACT_ID), Column.CONTRACT_ID,
                RecordType.CONTRACT);
        contract.recordPayment(amount(line, Column.AMOUNT), date(line, Column.PAID_ON),
                line.get(Column.DESCRIPTION));
        paymentIds.add(id);
    }

    /**
     * Sprawdza wczytane umowy względem oferty (usługi dostępne w formie wypoczynku, limity w cenie,
     * portfel tylko na wycieczkowcu, dynamiczny pakiet z usługą). Błąd jest zgłaszany przy wierszu umowy.
     * Sprawdzenie pomijamy, gdy plik ma wcześniejsze błędy, bo brakujące pozycje dałyby błędy pozorne.
     */
    private void checkOffers() {
        contracts.forEach((id, contract) -> {
            try {
                contract.checkOffer();
            } catch (IllegalArgumentException e) {
                error(contractLines.get(id), RecordType.CONTRACT, e.getMessage());
            }
        });
    }

    // --- Pola ---

    private static boolean isBlank(Line line, Column column) {
        return line.get(column).isBlank();
    }

    private static String text(Line line, Column column) {
        String value = line.get(column);
        if (value.isBlank()) {
            throw new IllegalArgumentException("brak wartości w kolumnie „" + column.header() + "”.");
        }
        return value;
    }

    private static Long id(Line line, Column column) {
        String value = text(line, column).strip();
        try {
            long id = Long.parseLong(value);
            if (id > 0) {
                return id;
            }
            throw invalidId(column, value);
        } catch (NumberFormatException e) {
            throw invalidId(column, value);
        }
    }

    private static IllegalArgumentException invalidId(Column column, String value) {
        return new IllegalArgumentException("kolumna „" + column.header()
                + "” musi zawierać dodatnią liczbę całkowitą, a zawiera „" + value + "”.");
    }

    /** Identyfikator rekordu, który nie może się powtórzyć wśród rekordów tego samego rodzaju. */
    private static Long newId(Line line, Set<Long> usedIds) {
        Long id = id(line, Column.ID);
        if (usedIds.contains(id)) {
            throw new IllegalArgumentException("identyfikator " + id + " powtarza się w rekordach " + line.type() + ".");
        }
        return id;
    }

    private static BigDecimal amount(Line line, Column column) {
        String value = text(line, column).strip();
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("kolumna „" + column.header()
                    + "” musi zawierać kwotę z kropką dziesiętną, np. 2400.00, a zawiera „" + value + "”.");
        }
    }

    private static int integer(Line line, Column column) {
        String value = text(line, column).strip();
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("kolumna „" + column.header()
                    + "” musi zawierać liczbę całkowitą, a zawiera „" + value + "”.");
        }
    }

    private static LocalDate date(Line line, Column column) {
        String value = text(line, column).strip();
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("kolumna „" + column.header()
                    + "” musi zawierać datę w formacie RRRR-MM-DD, a zawiera „" + value + "”.");
        }
    }

    private static <E extends Enum<E>> E enumValue(Line line, Column column, Class<E> type) {
        String value = text(line, column).strip();
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("kolumna „" + column.header() + "” musi zawierać jedną z wartości "
                    + Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "))
                    + ", a zawiera „" + value + "”.");
        }
    }

    private static <T> T reference(Map<Long, T> records, Long id, Column column, RecordType referencedType) {
        T referenced = records.get(id);
        if (referenced == null) {
            throw new IllegalArgumentException("kolumna „" + column.header() + "” wskazuje identyfikator " + id
                    + ", a w pliku nie ma poprawnego rekordu " + referencedType + " o tym identyfikatorze.");
        }
        return referenced;
    }

    // --- Błędy ---

    private void error(int lineNumber, RecordType type, String message) {
        if (errors.size() >= MAX_ERRORS) {
            errorsTruncated = true;
            return;
        }
        String where = type == null ? "Wiersz " + lineNumber : "Wiersz " + lineNumber + " (" + type + ")";
        errors.add(where + ": " + message);
    }
}

package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVPrinter;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.contract.ContractItem;
import pl.agh.to.biuropodrozy.contract.Payment;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.csv.CsvLayout.Column;
import pl.agh.to.biuropodrozy.csv.CsvLayout.RecordType;
import pl.agh.to.biuropodrozy.csv.CsvLayout.Row;
import pl.agh.to.biuropodrozy.person.Person;

/**
 * Testy jednostkowe odczytu i walidacji pliku CSV, bez Springa i bazy.
 */
class CsvDataReaderTest {

    // --- Budowanie plików testowych ---

    private static Row agency(long id, String name) {
        return CsvLayout.row(RecordType.AGENCY).set(Column.ID, id).set(Column.NAME, name);
    }

    private static Row person(long id, String firstName, String lastName) {
        return CsvLayout.row(RecordType.PERSON).set(Column.ID, id)
                .set(Column.FIRST_NAME, firstName).set(Column.LAST_NAME, lastName);
    }

    private static Row service(long id, String name) {
        return CsvLayout.row(RecordType.SERVICE).set(Column.ID, id).set(Column.NAME, name);
    }

    private static Row provider(long id, String name, String type) {
        return CsvLayout.row(RecordType.PROVIDER).set(Column.ID, id).set(Column.NAME, name)
                .set(Column.PROVIDER_TYPE, type);
    }

    private static Row categorized(long id, String name, String category, Long providerId) {
        return service(id, name).set(Column.CATEGORY, category).set(Column.PROVIDER_ID, providerId);
    }

    private static Row payment(long id, long contractId, String amount, String paidOn, String description) {
        return CsvLayout.row(RecordType.PAYMENT).set(Column.ID, id).set(Column.CONTRACT_ID, contractId)
                .set(Column.AMOUNT, amount).set(Column.PAID_ON, paidOn).set(Column.DESCRIPTION, description);
    }

    private static Row price(long id, long serviceId, String unitPrice) {
        return CsvLayout.row(RecordType.PRICE).set(Column.ID, id)
                .set(Column.SERVICE_ID, serviceId).set(Column.UNIT_PRICE, unitPrice);
    }

    private static Row contract(long id, String number, long agencyId, long clientId, String type,
                                String start, String end, String basePrice) {
        return CsvLayout.row(RecordType.CONTRACT).set(Column.ID, id).set(Column.CONTRACT_NUMBER, number)
                .set(Column.AGENCY_ID, agencyId).set(Column.CLIENT_ID, clientId).set(Column.HOLIDAY_TYPE, type)
                .set(Column.START_DATE, start).set(Column.END_DATE, end).set(Column.PLACE, "Gdynia")
                .set(Column.BASE_PRICE, basePrice);
    }

    private static Row cruise(long id, String number, long clientId) {
        return contract(id, number, 1, clientId, "CRUISE", "2027-07-10", "2027-07-17", "2400.00");
    }

    private static Row companion(long contractId, long personId) {
        return CsvLayout.row(RecordType.COMPANION).set(Column.CONTRACT_ID, contractId).set(Column.PERSON_ID, personId);
    }

    private static Row item(long id, long contractId, long serviceId, String name, String price, String quantity,
                            String charge) {
        return CsvLayout.row(RecordType.ITEM).set(Column.ID, id).set(Column.CONTRACT_ID, contractId)
                .set(Column.SERVICE_ID, serviceId).set(Column.SERVICE_NAME, name)
                .set(Column.AGREED_UNIT_PRICE, price).set(Column.QUANTITY, quantity).set(Column.CHARGE, charge);
    }

    /** Pełny poprawny zestaw: umowa za 2500 zł z ceną uzgodnioną 50 zł przy cenie bieżącej 80 zł. */
    private static List<Row> validRows() {
        return List.of(
                agency(1, "Słoneczne Podróże"),
                person(1, "Anna", "Kowalska"),
                person(2, "Jan", "Kowalski"),
                person(3, "Łucja", "Żółkiewska"),
                service(1, "Fitness"),
                service(2, "Wycieczka do Gdańska"),
                service(3, "Nocleg"),
                price(1, 1, "80.00"),
                price(2, 2, "150.00"),
                cruise(1, "M1/001", 1),
                companion(1, 2),
                item(1, 1, 2, "Wycieczka do Gdańska", "150.00", "1", "INCLUDED"),
                item(2, 1, 1, "Fitness", "50.00", "2", "EXTRA"));
    }

    private static String csv(List<Row> rows) {
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer, CsvLayout.WRITE_FORMAT)) {
            for (Row row : rows) {
                printer.printRecord(row.values());
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return writer.toString();
    }

    private static String csv(Row... rows) {
        return csv(List.of(rows));
    }

    private static List<String> errorsOf(String content) {
        CsvImportException exception = catchThrowableOfType(CsvImportException.class, () -> CsvDataReader.read(content));
        assertThat(exception).as("plik powinien zostać odrzucony").isNotNull();
        return exception.getErrors();
    }

    // --- Poprawne pliki ---

    @Test
    void validFileIsReadIntoObjectsWithRelationsAndHistoricalPrices() {
        ImportedData data = CsvDataReader.read(CsvLayout.BOM + csv(validRows()));

        assertThat(data.summary()).isEqualTo(new ImportSummary(1, 3, 3, 2, 1, 1, 2));
        TravelContract contract = data.contracts().get(0);
        assertThat(contract.getNumber()).isEqualTo("M1/001");
        assertThat(contract.getAgency()).isSameAs(data.agencies().get(0));
        assertThat(contract.getClient()).isSameAs(data.people().get(0));
        assertThat(contract.getCompanions()).extracting(Person::fullName).containsExactly("Jan Kowalski");
        assertThat(contract.getItems()).extracting(ContractItem::getServiceName, ContractItem::getAgreedUnitPrice)
                .containsExactly(
                        tuple("Wycieczka do Gdańska", new BigDecimal("150.00")),
                        tuple("Fitness", new BigDecimal("50.00")));
        assertThat(contract.getItems().get(1).getService()).isSameAs(data.services().get(0));
        assertThat(contract.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(data.prices().get(0).getUnitPrice()).isEqualTo(new BigDecimal("80.00"));
    }

    @Test
    void fileWithoutBomIsAlsoAccepted() {
        assertThat(CsvDataReader.read(csv(validRows())).summary().contracts()).isEqualTo(1);
    }

    @Test
    void recordOrderInFileDoesNotMatter() {
        List<Row> reversed = new ArrayList<>(validRows());
        Collections.reverse(reversed);

        assertThat(CsvDataReader.read(csv(reversed)).contracts().get(0).totalAmount())
                .isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void historicalServiceNameFromItemIsKept() {
        List<Row> rows = new ArrayList<>(validRows());
        rows.set(rows.size() - 1, item(2, 1, 1, "Siłownia (dawna nazwa)", "50.00", "2", "EXTRA"));

        TravelContract contract = CsvDataReader.read(csv(rows)).contracts().get(0);

        assertThat(contract.getItems().get(1).getServiceName()).isEqualTo("Siłownia (dawna nazwa)");
        assertThat(contract.getItems().get(1).getService().getName()).isEqualTo("Fitness");
    }

    // --- Budowa pliku ---

    @Test
    void emptyFileIsRejected() {
        assertThat(errorsOf("")).containsExactly("Plik jest pusty: brak nagłówka i danych.");
        assertThat(errorsOf(CsvLayout.BOM + "  \r\n")).hasSize(1);
    }

    @Test
    void wrongHeaderIsRejected() {
        assertThat(errorsOf("record_type,id,nazwa\r\nAGENCY,1,Biuro\r\n"))
                .singleElement().asString().startsWith("Nagłówek pliku nie zgadza się z formatem.");
    }

    @Test
    void unclosedQuoteIsRejected() {
        String broken = csv(agency(1, "Biuro")) + "AGENCY,2,\"Biuro bez końca" + ",".repeat(CsvLayout.HEADER.length - 3);

        assertThat(errorsOf(broken)).singleElement().asString().contains("niepoprawną budowę");
    }

    @Test
    void unknownRecordTypeAndWrongColumnCountAreReportedWithLineNumbers() {
        String content = csv(agency(1, "Biuro")) + "KLIENT" + ",".repeat(CsvLayout.HEADER.length - 1) + "\r\n"
                + "PERSON,1,,Anna\r\n";

        assertThat(errorsOf(content)).containsExactly(
                "Wiersz 3: nieznany rodzaj rekordu „KLIENT” (dozwolone: AGENCY, PERSON, PROVIDER, SERVICE, PRICE, "
                        + "CONTRACT, COMPANION, ITEM, PAYMENT).",
                "Wiersz 4: liczba kolumn 4 zamiast " + CsvLayout.HEADER.length + ".");
    }

    // --- Pola wymagane i formaty ---

    @Test
    void missingRequiredFieldIsReportedWithLineAndColumn() {
        assertThat(errorsOf(csv(agency(1, "Biuro"), person(1, "Anna", ""))))
                .containsExactly("Wiersz 3 (PERSON): brak wartości w kolumnie „last_name”.");
    }

    @Test
    void invalidNumbersDatesAndEnumValuesAreAllReportedTogether() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                contract(1, "M1/001", 1, 1, "CRUISE", "2027-07-10", "2027-07-17", "2400,00"),
                contract(2, "M1/002", 1, 1, "CRUISE", "10.07.2027", "2027-07-17", "2400.00"),
                contract(3, "M1/003", 1, 1, "REJS", "2027-07-10", "2027-07-17", "2400.00"),
                contract(4, "M1/004", 1, 1, "CRUISE", "2027-07-10", "2027-07-17", "-1"),
                agency(-5, "Ujemne id")));

        assertThat(errors).containsExactly(
                "Wiersz 8 (AGENCY): kolumna „id” musi zawierać dodatnią liczbę całkowitą, a zawiera „-5”.",
                "Wiersz 4 (CONTRACT): kolumna „base_price” musi zawierać kwotę z kropką dziesiętną, np. 2400.00, "
                        + "a zawiera „2400,00”.",
                "Wiersz 5 (CONTRACT): kolumna „start_date” musi zawierać datę w formacie RRRR-MM-DD, "
                        + "a zawiera „10.07.2027”.",
                "Wiersz 6 (CONTRACT): kolumna „holiday_type” musi zawierać jedną z wartości ALL_INCLUSIVE, CRUISE, "
                        + "DYNAMIC_PACKAGE, a zawiera „REJS”.",
                "Wiersz 7 (CONTRACT): Pole „Cena bazowa” nie może być ujemne.");
    }

    @Test
    void lineNumbersAccountForFieldsSpanningSeveralLines() {
        List<String> errors = errorsOf(csv(agency(1, "Biuro\nz nazwą w dwóch liniach"), person(1, "", "Kowalska")));

        assertThat(errors).containsExactly("Wiersz 4 (PERSON): brak wartości w kolumnie „first_name”.");
    }

    @Test
    void lineNumbersAccountForEmptyLines() {
        String header = String.join(",", CsvLayout.HEADER) + "\r\n";
        String badPerson = String.join(",", person(2, "", "Nowak").values()) + "\r\n";
        String goodPerson = String.join(",", person(1, "Anna", "Kowalska").values()) + "\r\n";

        assertThat(errorsOf(header + "\r\n" + badPerson))
                .containsExactly("Wiersz 3 (PERSON): brak wartości w kolumnie „first_name”.");
        assertThat(errorsOf(header + goodPerson + "\r\n   \r\n" + badPerson))
                .containsExactly("Wiersz 5 (PERSON): brak wartości w kolumnie „first_name”.");
    }

    @Test
    void emptyLinesBetweenAndAfterRecordsAreIgnored() {
        String content = csv(validRows()).replace("PERSON,2,", "\r\nPERSON,2,") + "\r\n\r\n";

        assertThat(CsvDataReader.read(content).summary().people()).isEqualTo(3);
    }

    // --- Duplikaty ---

    @Test
    void duplicatedIdsNumbersNamesAndPricesAreRejected() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                person(1, "Jan", "Kowalski"),
                service(1, "Fitness"),
                service(2, " fitness "),
                price(1, 1, "50.00"),
                price(2, 1, "60.00"),
                cruise(1, "M1/001", 1),
                cruise(2, "m1/001", 1)));

        assertThat(errors).containsExactly(
                "Wiersz 4 (PERSON): identyfikator 1 powtarza się w rekordach PERSON.",
                "Wiersz 6 (SERVICE): usługa o nazwie „fitness” występuje w pliku więcej niż raz.",
                "Wiersz 8 (PRICE): usługa „Fitness” ma w pliku więcej niż jedną cenę.",
                "Wiersz 10 (CONTRACT): numer umowy „m1/001” występuje w pliku więcej niż raz.");
    }

    // --- Powiązania i reguły umowy ---

    @Test
    void referencesToMissingRecordsAreRejected() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                service(1, "Fitness"),
                contract(1, "M1/001", 99, 1, "CRUISE", "2027-07-10", "2027-07-17", "2400.00"),
                cruise(2, "M1/002", 1),
                companion(2, 42),
                item(1, 2, 7, "Masaż", "10.00", "1", "EXTRA"),
                item(2, 1, 1, "Fitness", "10.00", "1", "EXTRA")));

        assertThat(errors).containsExactly(
                "Wiersz 5 (CONTRACT): kolumna „agency_id” wskazuje identyfikator 99, a w pliku nie ma poprawnego "
                        + "rekordu AGENCY o tym identyfikatorze.",
                "Wiersz 7 (COMPANION): kolumna „person_id” wskazuje identyfikator 42, a w pliku nie ma poprawnego "
                        + "rekordu PERSON o tym identyfikatorze.",
                "Wiersz 8 (ITEM): kolumna „service_id” wskazuje identyfikator 7, a w pliku nie ma poprawnego "
                        + "rekordu SERVICE o tym identyfikatorze.",
                "Wiersz 9 (ITEM): kolumna „contract_id” wskazuje identyfikator 1, a w pliku nie ma poprawnego "
                        + "rekordu CONTRACT o tym identyfikatorze.");
    }

    @Test
    void contractRulesFromModelAreAppliedDuringImport() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                person(2, "Jan", "Kowalski"),
                service(1, "Fitness"),
                price(1, 1, "-5.00"),
                cruise(1, "M1/001", 1),
                contract(2, "M1/002", 1, 1, "CRUISE", "2027-07-17", "2027-07-10", "2400.00"),
                companion(1, 1),
                companion(1, 2),
                companion(1, 2),
                item(1, 1, 1, "Fitness", "50.00", "0", "EXTRA"),
                item(2, 1, 1, "Fitness", "50.00", "1", "GRATIS")));

        assertThat(errors).containsExactly(
                "Wiersz 6 (PRICE): Pole „Cena jednostkowa” nie może być ujemne.",
                "Wiersz 8 (CONTRACT): Data zakończenia nie może być wcześniejsza niż data rozpoczęcia.",
                "Wiersz 9 (COMPANION): Anna Kowalska podpisuje tę umowę i nie może być jednocześnie osobą "
                        + "towarzyszącą.",
                "Wiersz 11 (COMPANION): Jan Kowalski jest już osobą towarzyszącą w tej umowie.",
                "Wiersz 12 (ITEM): Ilość musi być liczbą całkowitą od 1 do 9999.",
                "Wiersz 13 (ITEM): kolumna „charge” musi zawierać jedną z wartości INCLUDED, EXTRA, a zawiera „GRATIS”.");
    }

    @Test
    void numberOfReportedErrorsIsLimited() {
        List<Row> rows = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            rows.add(person(i, "Osoba", ""));
        }

        List<String> errors = errorsOf(csv(rows));

        assertThat(errors).hasSize(CsvDataReader.MAX_ERRORS + 1);
        assertThat(errors.get(errors.size() - 1)).isEqualTo("Pokazano pierwsze 50 błędów.");
    }

    // --- Format m2: wykonawcy, kategorie, portfel, wpłaty ---

    @Test
    void providersCategoriesWalletAndPaymentsAreReadAndLinked() {
        List<Row> rows = new ArrayList<>(validRows());
        rows.add(1, provider(1, "SPA Relax", "SPA"));
        rows.set(5, categorized(1, "Fitness", "FITNESS", 1L));
        rows.set(rows.indexOf(rows.stream().filter(r -> r.values().get(0).equals("CONTRACT")).findFirst().get()),
                cruise(1, "M1/001", 1).set(Column.PASSENGER_WALLET, "1000.00"));
        rows.add(payment(1, 1, "500.00", "2027-05-01", "Zaliczka"));

        ImportedData data = CsvDataReader.read(csv(rows));

        assertThat(data.summary()).isEqualTo(new ImportSummary(1, 3, 3, 2, 1, 1, 2, 1, 1));
        assertThat(data.providers()).hasSize(1);
        assertThat(data.services().get(0).getCategory()).isEqualTo(ServiceCategory.FITNESS);
        assertThat(data.services().get(0).getProvider()).isSameAs(data.providers().get(0));
        TravelContract contract = data.contracts().get(0);
        assertThat(contract.getPassengerWallet()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(contract.totalPaid()).isEqualTo(new BigDecimal("500.00"));
        assertThat(contract.getPayments()).extracting(Payment::getDescription).containsExactly("Zaliczka");
    }

    @Test
    void fileInTheFormatOfM1IsStillAccepted() {
        String full = csv(validRows());
        String legacy = full.lines()
                .map(line -> String.join(",", Arrays.copyOf(line.split(",", -1), CsvLayout.LEGACY_HEADER.length)))
                .collect(Collectors.joining("\r\n", "", "\r\n"));

        assertThat(legacy).startsWith(String.join(",", CsvLayout.LEGACY_HEADER));
        ImportedData data = CsvDataReader.read(legacy);

        assertThat(data.summary()).isEqualTo(new ImportSummary(1, 3, 3, 2, 1, 1, 2));
        assertThat(data.providers()).isEmpty();
        assertThat(data.services()).allMatch(service -> service.getCategory() == null);
        assertThat(data.contracts().get(0).getPassengerWallet()).isEqualByComparingTo("0");
    }

    @Test
    void categoryAndProviderMustBeGivenTogetherAndMatchInType() {
        List<String> errors = errorsOf(csv(
                provider(1, "SPA Relax", "SPA"),
                categorized(1, "Fitness", "FITNESS", null),
                categorized(2, "Masaż", null, 1L),
                categorized(3, "Lot", "FLIGHT", 1L),
                categorized(4, "Nurkowanie", "NURKOWANIE", 1L),
                categorized(5, "Siłownia", "FITNESS", 9L)));

        assertThat(errors).hasSize(5);
        assertThat(errors).allMatch(error -> error.contains("(SERVICE)"));
        assertThat(errors.get(3)).contains("category");
        assertThat(errors.get(4)).contains("provider_id");
    }

    @Test
    void providerWithUnknownTypeOrDuplicatedNameIsRejected() {
        List<String> errors = errorsOf(csv(
                provider(1, "SPA Relax", "SPA"),
                provider(2, "spa relax", "SPA"),
                provider(3, "Dziwny", "KOSMOS")));

        assertThat(errors).hasSize(2);
        assertThat(errors.get(0)).startsWith("Wiersz 3 (PROVIDER):").contains("więcej niż raz");
        assertThat(errors.get(1)).startsWith("Wiersz 4 (PROVIDER):").contains("provider_type");
    }

    @Test
    void walletOutsideCruiseAndEmptyDynamicPackageAreReportedAtTheContractLine() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                contract(1, "M2/001", 1, 1, "ALL_INCLUSIVE", "2027-07-10", "2027-07-17", "4000.00")
                        .set(Column.PASSENGER_WALLET, "500.00"),
                contract(2, "M2/002", 1, 1, "DYNAMIC_PACKAGE", "2027-08-10", "2027-08-17", "1000.00")));

        assertThat(errors).hasSize(2);
        assertThat(errors.get(0)).startsWith("Wiersz 4 (CONTRACT):").contains("Portfel pasażera");
        assertThat(errors.get(1)).startsWith("Wiersz 5 (CONTRACT):").contains("co najmniej jednej usługi");
    }

    @Test
    void serviceNotAvailableInTheOfferIsReportedAtTheContractLine() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                provider(1, "Auto-Rent", "CAR_RENTAL"),
                categorized(1, "Samochód", "CAR_RENTAL", 1L),
                price(1, 1, "300.00"),
                cruise(1, "M2/001", 1),
                item(1, 1, 1, "Samochód", "300.00", "1", "EXTRA")));

        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).startsWith("Wiersz 7 (CONTRACT):").contains("nie jest dostępna");
    }

    @Test
    void paymentsMustReferToAnExistingContractAndHaveValidFields() {
        List<String> errors = errorsOf(csv(
                agency(1, "Biuro"),
                person(1, "Anna", "Kowalska"),
                cruise(1, "M2/001", 1),
                payment(1, 9, "100.00", "2027-05-01", null),
                payment(2, 1, "0.00", "2027-05-01", null),
                payment(3, 1, "100.00", "1.05.2027", null),
                payment(4, 1, "", "2027-05-01", null)));

        assertThat(errors).hasSize(4);
        assertThat(errors).allMatch(error -> error.contains("(PAYMENT)"));
    }
}

package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.commons.csv.CSVPrinter;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.contract.ContractItem;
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
                "Wiersz 3: nieznany rodzaj rekordu „KLIENT” (dozwolone: AGENCY, PERSON, SERVICE, PRICE, CONTRACT, "
                        + "COMPANION, ITEM).",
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
}

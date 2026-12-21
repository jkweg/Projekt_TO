package pl.agh.to.biuropodrozy.csv;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.agency.TravelAgencyRepository;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.PriceListEntryRepository;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.catalog.TravelServiceRepository;
import pl.agh.to.biuropodrozy.contract.ContractItem;
import pl.agh.to.biuropodrozy.contract.Payment;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.contract.TravelContractRepository;
import pl.agh.to.biuropodrozy.csv.CsvLayout.Column;
import pl.agh.to.biuropodrozy.csv.CsvLayout.RecordType;
import pl.agh.to.biuropodrozy.csv.CsvLayout.Row;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.person.PersonRepository;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;
import pl.agh.to.biuropodrozy.provider.ServiceProviderRepository;

/**
 * Eksport wszystkich danych biura do jednego pliku CSV w formacie {@link CsvLayout}.
 *
 * <p>Plik zawiera także wykonawców, kategorie usług, portfel pasażera i wpłaty (m2) oraz
 * rekordy niewykorzystane w umowach (np. osoby bez umowy, usługi bez ceny),
 * bieżący cennik oraz ceny uzgodnione w pozycjach umów, dzięki czemu import odtworzy pełny stan.
 * Odczyt całości odbywa się w jednej transakcji, więc plik jest spójnym obrazem bazy.
 */
@Service
@Transactional(readOnly = true)
public class CsvExportService {

    private static final Sort BY_ID = Sort.by("id");

    private final TravelAgencyRepository agencies;
    private final PersonRepository people;
    private final ServiceProviderRepository providers;
    private final TravelServiceRepository services;
    private final PriceListEntryRepository priceList;
    private final TravelContractRepository contracts;

    public CsvExportService(TravelAgencyRepository agencies, PersonRepository people,
                            ServiceProviderRepository providers, TravelServiceRepository services,
                            PriceListEntryRepository priceList, TravelContractRepository contracts) {
        this.agencies = agencies;
        this.people = people;
        this.providers = providers;
        this.services = services;
        this.priceList = priceList;
        this.contracts = contracts;
    }

    /** Eksport do tekstu, np. do pobrania jako plik w przeglądarce. */
    public String exportAll() {
        StringWriter writer = new StringWriter();
        exportAll(writer);
        return writer.toString();
    }

    /**
     * Zapisuje wszystkie dane do podanego strumienia (BOM UTF-8, nagłówek, rekordy).
     * Strumień nie jest zamykany: odpowiada za to wywołujący.
     */
    public void exportAll(Writer out) {
        try {
            out.write(CsvLayout.BOM);
            CSVPrinter printer = new CSVPrinter(out, CsvLayout.WRITE_FORMAT);
            for (TravelAgency agency : agencies.findAll(BY_ID)) {
                print(printer, CsvLayout.row(RecordType.AGENCY)
                        .set(Column.ID, agency.getId())
                        .set(Column.NAME, agency.getName()));
            }
            for (Person person : people.findAll(BY_ID)) {
                print(printer, CsvLayout.row(RecordType.PERSON)
                        .set(Column.ID, person.getId())
                        .set(Column.FIRST_NAME, person.getFirstName())
                        .set(Column.LAST_NAME, person.getLastName()));
            }
            for (ServiceProvider provider : providers.findAll(BY_ID)) {
                print(printer, CsvLayout.row(RecordType.PROVIDER)
                        .set(Column.ID, provider.getId())
                        .set(Column.NAME, provider.getName())
                        .set(Column.PROVIDER_TYPE, provider.getType()));
            }
            for (TravelService service : services.findAll(BY_ID)) {
                print(printer, CsvLayout.row(RecordType.SERVICE)
                        .set(Column.ID, service.getId())
                        .set(Column.NAME, service.getName())
                        .set(Column.CATEGORY, service.getCategory())
                        .set(Column.PROVIDER_ID, service.getProvider() == null ? null : service.getProvider().getId()));
            }
            for (PriceListEntry entry : priceList.findAll(BY_ID)) {
                print(printer, CsvLayout.row(RecordType.PRICE)
                        .set(Column.ID, entry.getId())
                        .set(Column.SERVICE_ID, entry.getService().getId())
                        .set(Column.UNIT_PRICE, entry.getUnitPrice()));
            }
            for (TravelContract contract : contracts.findAll(BY_ID)) {
                printContract(printer, contract);
            }
            printer.flush();
        } catch (IOException e) {
            throw new UncheckedIOException("Nie udało się zapisać pliku CSV.", e);
        }
    }

    private void printContract(CSVPrinter printer, TravelContract contract) throws IOException {
        print(printer, CsvLayout.row(RecordType.CONTRACT)
                .set(Column.ID, contract.getId())
                .set(Column.CONTRACT_NUMBER, contract.getNumber())
                .set(Column.AGENCY_ID, contract.getAgency().getId())
                .set(Column.CLIENT_ID, contract.getClient().getId())
                .set(Column.HOLIDAY_TYPE, contract.getHolidayType())
                .set(Column.START_DATE, contract.getPeriod().startDate())
                .set(Column.END_DATE, contract.getPeriod().endDate())
                .set(Column.PLACE, contract.getPlace())
                .set(Column.BASE_PRICE, contract.getBasePrice())
                .set(Column.PASSENGER_WALLET, contract.getPassengerWallet()));
        for (Person companion : contract.getCompanions()) {
            print(printer, CsvLayout.row(RecordType.COMPANION)
                    .set(Column.CONTRACT_ID, contract.getId())
                    .set(Column.PERSON_ID, companion.getId()));
        }
        for (ContractItem item : contract.getItems()) {
            print(printer, CsvLayout.row(RecordType.ITEM)
                    .set(Column.ID, item.getId())
                    .set(Column.CONTRACT_ID, contract.getId())
                    .set(Column.SERVICE_ID, item.getService().getId())
                    .set(Column.SERVICE_NAME, item.getServiceName())
                    .set(Column.AGREED_UNIT_PRICE, item.getAgreedUnitPrice())
                    .set(Column.QUANTITY, item.getQuantity())
                    .set(Column.CHARGE, item.getCharge()));
        }
        for (Payment payment : contract.getPayments()) {
            print(printer, CsvLayout.row(RecordType.PAYMENT)
                    .set(Column.ID, payment.getId())
                    .set(Column.CONTRACT_ID, contract.getId())
                    .set(Column.AMOUNT, payment.getAmount())
                    .set(Column.PAID_ON, payment.getPaidOn())
                    .set(Column.DESCRIPTION, payment.getDescription()));
        }
    }

    private static void print(CSVPrinter printer, Row row) throws IOException {
        printer.printRecord(row.values());
    }
}

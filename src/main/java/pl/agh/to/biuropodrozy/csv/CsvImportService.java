package pl.agh.to.biuropodrozy.csv;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.agency.TravelAgencyRepository;
import pl.agh.to.biuropodrozy.catalog.PriceListEntryRepository;
import pl.agh.to.biuropodrozy.catalog.TravelServiceRepository;
import pl.agh.to.biuropodrozy.contract.TravelContractRepository;
import pl.agh.to.biuropodrozy.person.PersonRepository;
import pl.agh.to.biuropodrozy.provider.ServiceProviderRepository;

/**
 * Import danych z pliku CSV.
 *
 * <p>Zasada m1 (obowiązuje także w m2): poprawny import odtwarza cały stan z pliku, czyli zastępuje wszystkie dotychczasowe dane.
 * Najpierw cały plik jest sprawdzany bez zmian w bazie ({@link #preview}); użytkownik widzi wtedy,
 * co zostanie wczytane, i potwierdza operację. Zastąpienie ({@link #replaceAllData}) przebiega
 * w jednej transakcji: błędny plik lub błąd zapisu zostawia poprzedni stan, a ponowny import
 * tego samego pliku daje ten sam wynik.
 *
 * <p>Plik bez żadnego rekordu (sam nagłówek) jest odrzucany: jego import usunąłby wszystkie dane.
 */
@Service
public class CsvImportService {

    private final TravelAgencyRepository agencies;
    private final PersonRepository people;
    private final ServiceProviderRepository providers;
    private final TravelServiceRepository services;
    private final PriceListEntryRepository priceList;
    private final TravelContractRepository contracts;
    private final EntityManager entityManager;

    public CsvImportService(TravelAgencyRepository agencies, PersonRepository people,
                            ServiceProviderRepository providers, TravelServiceRepository services,
                            PriceListEntryRepository priceList, TravelContractRepository contracts,
                            EntityManager entityManager) {
        this.agencies = agencies;
        this.people = people;
        this.providers = providers;
        this.services = services;
        this.priceList = priceList;
        this.contracts = contracts;
        this.entityManager = entityManager;
    }

    /**
     * Sprawdza plik i zwraca liczbę rekordów do wczytania. Baza nie jest zmieniana.
     *
     * @throws CsvImportException gdy plik zawiera błędy
     */
    public ImportSummary preview(String csv) {
        return readNonEmpty(csv).summary();
    }

    /**
     * Zastępuje wszystkie dane w bazie danymi z pliku.
     *
     * @throws CsvImportException gdy plik zawiera błędy; baza pozostaje wtedy bez zmian
     */
    @Transactional
    public ImportSummary replaceAllData(String csv) {
        ImportedData data = readNonEmpty(csv);

        deleteAllData();

        agencies.saveAll(data.agencies());
        people.saveAll(data.people());
        providers.saveAll(data.providers());
        services.saveAll(data.services());
        priceList.saveAll(data.prices());
        contracts.saveAll(data.contracts());
        return data.summary();
    }

    static final String EMPTY_FILE_MESSAGE = "Plik nie zawiera żadnych rekordów, tylko nagłówek. "
            + "Import zastąpiłby wszystkie dane pustym stanem, dlatego został zablokowany.";

    private static ImportedData readNonEmpty(String csv) {
        ImportedData data = CsvDataReader.read(csv);
        if (data.summary().isEmpty()) {
            throw new CsvImportException(List.of(EMPTY_FILE_MESSAGE));
        }
        return data;
    }

    /** Usuwa dane w kolejności zgodnej z kluczami obcymi: najpierw umowy z pozycjami i uczestnikami. */
    private void deleteAllData() {
        contracts.deleteAll();
        contracts.flush();
        priceList.deleteAllInBatch();
        services.deleteAllInBatch();
        providers.deleteAllInBatch();
        people.deleteAllInBatch();
        agencies.deleteAllInBatch();
        // Obiekty wczytane przy usuwaniu umów nie istnieją już w bazie; czyścimy kontekst trwałości.
        entityManager.clear();
    }
}

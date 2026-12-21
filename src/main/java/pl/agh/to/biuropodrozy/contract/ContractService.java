package pl.agh.to.biuropodrozy.contract;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.person.PersonService;

/**
 * Zawieranie, zmiana i usuwanie umów.
 *
 * <p>Tworzenie i edycja całej umowy (dane, uczestnicy, pozycje) przebiega w jednej transakcji:
 * błąd dowolnego elementu, np. pozycji z niepoprawną ilością albo niezgodnej z ofertą formy
 * wypoczynku, wycofuje całą operację i w bazie zostaje poprzedni stan.
 */
@Service
@Transactional(readOnly = true)
public class ContractService {

    private final TravelContractRepository contracts;
    private final TravelAgencyService agencies;
    private final PersonService people;
    private final CatalogService catalog;

    public ContractService(TravelContractRepository contracts, TravelAgencyService agencies,
                           PersonService people, CatalogService catalog) {
        this.contracts = contracts;
        this.agencies = agencies;
        this.people = people;
        this.catalog = catalog;
    }

    /** Wszystkie umowy z uczestnikami i pozycjami, posortowane po numerze. */
    public List<TravelContract> findAll() {
        return contracts.findAllByOrderByNumberAscIdAsc();
    }

    public TravelContract get(Long id) {
        return contracts.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Umowa", id));
    }

    @Transactional
    public TravelContract create(ContractDraft draft) {
        TravelContract contract = new TravelContract(
                draft.number(),
                agencies.get(requiredId(draft.agencyId(), "Biuro podróży")),
                people.get(requiredId(draft.clientId(), "Klient")),
                draft.holidayType(),
                new TravelPeriod(draft.startDate(), draft.endDate()),
                draft.place(),
                draft.basePrice());
        if (contracts.existsByNumberIgnoreCase(contract.getNumber())) {
            throw duplicateNumber(contract.getNumber());
        }
        contract.changePassengerWallet(draft.passengerWallet());
        contract.replaceCompanions(loadPeople(draft.companionIds()));
        requireDistinctLines(draft.items());
        for (ItemLine line : draft.items()) {
            contract.addItem(currentPriceOf(catalog.getService(line.serviceId())), line.quantity(), line.charge());
        }
        contract.checkOffer();
        return contracts.save(contract);
    }

    /**
     * Zmienia całą umowę. Pozycje już zapisane zachowują uzgodnioną cenę (zmienia się tylko ilość),
     * nowe pozycje pobierają cenę z bieżącego cennika, a pozycje pominięte w formularzu są usuwane.
     */
    @Transactional
    public TravelContract update(Long id, ContractDraft draft) {
        TravelContract contract = get(id);
        // Unikalność sprawdzamy przed zmianą encji: zapytanie wymusza zapis zmian do bazy,
        // więc wcześniejsza zmiana numeru skończyłaby się błędem bazy zamiast czytelnym komunikatem.
        String number = TravelContract.validNumber(draft.number());
        if (contracts.existsByNumberIgnoreCaseAndIdNot(number, id)) {
            throw duplicateNumber(number);
        }
        contract.changeNumber(number);
        contract.assignAgency(agencies.get(requiredId(draft.agencyId(), "Biuro podróży")));
        contract.changeParticipants(
                people.get(requiredId(draft.clientId(), "Klient")),
                loadPeople(draft.companionIds()));
        contract.changeHolidayType(draft.holidayType());
        contract.reschedule(new TravelPeriod(draft.startDate(), draft.endDate()));
        contract.changePlace(draft.place());
        contract.changeBasePrice(draft.basePrice());
        contract.changePassengerWallet(draft.passengerWallet());
        synchronizeItems(contract, draft.items());
        // Błąd cofa transakcję, więc niezgodna z ofertą umowa nie trafia do bazy.
        contract.checkOffer();
        return contract;
    }

    /** Usuwa umowę wraz z jej pozycjami i powiązaniami z uczestnikami; osoby, usługi i biuro zostają. */
    @Transactional
    public void delete(Long id) {
        contracts.delete(get(id));
    }

    private void synchronizeItems(TravelContract contract, List<ItemLine> lines) {
        requireDistinctLines(lines);
        List<ContractItem> kept = new ArrayList<>();
        for (ItemLine line : lines) {
            TravelService service = catalog.getService(line.serviceId());
            ContractItem existing = contract.findItem(service, line.charge());
            if (existing != null) {
                contract.changeItemQuantity(existing, line.quantity());
                kept.add(existing);
            } else {
                kept.add(contract.addItem(currentPriceOf(service), line.quantity(), line.charge()));
            }
        }
        for (ContractItem item : List.copyOf(contract.getItems())) {
            if (kept.stream().noneMatch(keptItem -> keptItem == item)) {
                contract.removeItem(item);
            }
        }
    }

    private PriceListEntry currentPriceOf(TravelService service) {
        return catalog.findCurrentPrice(service.getId())
                .orElseThrow(() -> new IllegalArgumentException("Usługa „" + service.getName()
                        + "” nie ma ceny w cenniku, więc nie można jej dodać do umowy."));
    }

    private List<Person> loadPeople(List<Long> ids) {
        return ids.stream().map(people::get).toList();
    }

    private static void requireDistinctLines(List<ItemLine> lines) {
        Set<String> seen = new HashSet<>();
        for (ItemLine line : lines) {
            requiredId(line.serviceId(), "Usługa");
            if (!seen.add(line.serviceId() + "/" + line.charge())) {
                throw new IllegalArgumentException(
                        "Ta sama usługa została wybrana dwa razy z tym samym sposobem rozliczenia.");
            }
        }
    }

    private static Long requiredId(Long id, String label) {
        if (id == null) {
            throw new IllegalArgumentException("Pole „" + label + "” jest wymagane.");
        }
        return id;
    }

    private static IllegalArgumentException duplicateNumber(String number) {
        return new IllegalArgumentException("Umowa o numerze „" + number + "” już istnieje.");
    }
}

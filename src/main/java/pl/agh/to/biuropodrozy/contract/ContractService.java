package pl.agh.to.biuropodrozy.contract;

import java.math.BigDecimal;
import java.time.LocalDate;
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

    /**
     * Zamawia usługę dodatkową w zawartej umowie: dodaje pozycję dodatkowo płatną po cenie z bieżącego
     * cennika albo, gdy umowa ma już taką pozycję, zwiększa jej ilość (cena uzgodniona wcześniej zostaje).
     * Zamówienie musi być zgodne z ofertą formy wypoczynku, a koszt pokrywa portfel pasażera
     * (wycieczkowiec) lub zwiększa należność.
     */
    @Transactional
    public TravelContract orderExtra(Long contractId, Long serviceId, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException(
                    "Ilość musi być liczbą całkowitą od 1 do " + ContractItem.MAX_QUANTITY + ".");
        }
        TravelContract contract = get(contractId);
        TravelService service = catalog.getService(requiredId(serviceId, "Usługa"));
        ContractItem existing = contract.findItem(service, ItemCharge.EXTRA);
        if (existing != null) {
            contract.changeItemQuantity(existing, existing.getQuantity() + quantity);
        } else {
            contract.addItem(currentPriceOf(service), quantity, ItemCharge.EXTRA);
        }
        contract.checkOffer();
        return contract;
    }

    /**
     * Wycofuje usługę dodatkową z umowy. Usługi wliczonej w cenę nie wycofuje się tą drogą,
     * bo jest częścią uzgodnionej oferty (zmienia ją edycja umowy).
     */
    @Transactional
    public TravelContract cancelExtra(Long contractId, Long itemId) {
        TravelContract contract = get(contractId);
        ContractItem item = contract.getItems().stream()
                .filter(candidate -> candidate.getId() != null && candidate.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Pozycja umowy", itemId));
        if (item.getCharge() != ItemCharge.EXTRA) {
            throw new IllegalArgumentException("Usługa „" + item.getServiceName()
                    + "” jest wliczona w cenę umowy; zmień ją w edycji umowy.");
        }
        contract.removeItem(item);
        contract.checkOffer();
        return contract;
    }

    /**
     * Usuwa umowę wraz z jej pozycjami i powiązaniami z uczestnikami; osoby, usługi i biuro zostają.
     * Umowy z zaksięgowanymi wpłatami nie można usunąć: wpłaty są dokumentem księgowości.
     */
    @Transactional
    public void delete(Long id) {
        TravelContract contract = get(id);
        if (!contract.getPayments().isEmpty()) {
            throw new IllegalArgumentException("Nie można usunąć umowy " + contract.getNumber()
                    + ": ma zaksięgowane wpłaty (" + contract.getPayments().size()
                    + "). Najpierw usuń błędne wpłaty w księgowości.");
        }
        contracts.delete(contract);
    }

    /** Rejestruje wpłatę klienta na poczet umowy (robi to księgowość). */
    @Transactional
    public TravelContract recordPayment(Long contractId, BigDecimal amount, LocalDate paidOn, String description) {
        TravelContract contract = get(contractId);
        contract.recordPayment(amount, paidOn, description);
        return contract;
    }

    /** Usuwa zaksięgowaną wpłatę (np. omyłkową). */
    @Transactional
    public TravelContract removePayment(Long contractId, Long paymentId) {
        TravelContract contract = get(contractId);
        Payment payment = contract.getPayments().stream()
                .filter(candidate -> candidate.getId() != null && candidate.getId().equals(paymentId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Wpłata", paymentId));
        contract.removePayment(payment);
        return contract;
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

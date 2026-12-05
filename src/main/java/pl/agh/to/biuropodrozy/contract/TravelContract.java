package pl.agh.to.biuropodrozy.contract;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.common.MoneyRules;
import pl.agh.to.biuropodrozy.common.TextRules;
import pl.agh.to.biuropodrozy.person.Person;

/**
 * Umowa zawarta przez biuro podróży z klientem.
 *
 * <p>Klient podpisuje umowę i zawsze w niej uczestniczy. Osoby towarzyszące to pozostali
 * uczestnicy; pusta lista oznacza wyjazd solo. Ta sama osoba może być klientem jednej umowy
 * i osobą towarzyszącą na innej, ale w obrębie jednej umowy występuje tylko raz.
 *
 * <p>Należność = cena bazowa + suma (ilość × uzgodniona cena) pozycji dodatkowo płatnych.
 */
public class TravelContract {

    public static final int NUMBER_MAX_LENGTH = 50;
    public static final int PLACE_MAX_LENGTH = 150;

    private String number;
    private TravelAgency agency;
    private Person client;
    private HolidayType holidayType;
    private TravelPeriod period;
    private String place;
    private BigDecimal basePrice;
    private final List<Person> companions = new ArrayList<>();
    private final List<ContractItem> items = new ArrayList<>();

    public TravelContract(String number, TravelAgency agency, Person client, HolidayType holidayType,
                          TravelPeriod period, String place, BigDecimal basePrice) {
        changeNumber(number);
        assignAgency(agency);
        changeClient(client);
        changeHolidayType(holidayType);
        reschedule(period);
        changePlace(place);
        changeBasePrice(basePrice);
    }

    // --- Dane umowy ---

    public void changeNumber(String newNumber) {
        this.number = TextRules.requireText(newNumber, "Numer umowy", NUMBER_MAX_LENGTH);
    }

    public void assignAgency(TravelAgency newAgency) {
        this.agency = required(newAgency, "Biuro podróży");
    }

    /**
     * Zmienia klienta podpisującego umowę. Nowy klient nie może być już osobą towarzyszącą,
     * bo wtedy uczestniczyłby w umowie dwukrotnie.
     */
    public void changeClient(Person newClient) {
        required(newClient, "Klient");
        if (isCompanion(newClient)) {
            throw new IllegalArgumentException(newClient.fullName()
                    + " jest osobą towarzyszącą; usuń ją z tej listy, zanim zostanie klientem.");
        }
        this.client = newClient;
    }

    public void changeHolidayType(HolidayType newHolidayType) {
        this.holidayType = required(newHolidayType, "Typ wypoczynku");
    }

    /** Zmiana terminu nie zmienia cen zapisanych na pozycjach umowy. */
    public void reschedule(TravelPeriod newPeriod) {
        this.period = required(newPeriod, "Termin");
    }

    public void changePlace(String newPlace) {
        this.place = TextRules.requireText(newPlace, "Miejsce", PLACE_MAX_LENGTH);
    }

    public void changeBasePrice(BigDecimal newBasePrice) {
        this.basePrice = MoneyRules.requireNonNegativeAmount(newBasePrice, "Cena bazowa");
    }

    // --- Uczestnicy ---

    public void addCompanion(Person companion) {
        required(companion, "Osoba towarzysząca");
        if (samePerson(companion, client)) {
            throw new IllegalArgumentException(companion.fullName()
                    + " podpisuje tę umowę i nie może być jednocześnie osobą towarzyszącą.");
        }
        if (isCompanion(companion)) {
            throw new IllegalArgumentException(companion.fullName()
                    + " jest już osobą towarzyszącą w tej umowie.");
        }
        companions.add(companion);
    }

    public void removeCompanion(Person companion) {
        if (!companions.removeIf(existing -> samePerson(existing, companion))) {
            throw new IllegalArgumentException("Tej osoby nie ma wśród osób towarzyszących.");
        }
    }

    /**
     * Zastępuje całą listę osób towarzyszących (np. przy edycji formularza).
     * Najpierw sprawdzana jest cała nowa lista; przy błędzie poprzednia lista zostaje bez zmian.
     */
    public void replaceCompanions(List<Person> newCompanions) {
        List<Person> previous = List.copyOf(companions);
        companions.clear();
        try {
            for (Person companion : newCompanions) {
                addCompanion(companion);
            }
        } catch (RuntimeException e) {
            companions.clear();
            companions.addAll(previous);
            throw e;
        }
    }

    public boolean isSolo() {
        return companions.isEmpty();
    }

    /** Wszyscy uczestnicy: najpierw klient, potem osoby towarzyszące w kolejności dodania. */
    public List<Person> participants() {
        List<Person> all = new ArrayList<>();
        all.add(client);
        all.addAll(companions);
        return Collections.unmodifiableList(all);
    }

    // --- Pozycje i należność ---

    /**
     * Dodaje usługę po cenie obowiązującej teraz w cenniku. Cena jest kopiowana do pozycji,
     * więc późniejsza zmiana cennika nie zmienia tej umowy.
     */
    public ContractItem addItem(PriceListEntry currentPrice, int quantity, ItemCharge charge) {
        required(currentPrice, "Pozycja cennika");
        TravelService service = currentPrice.getService();
        boolean duplicate = items.stream().anyMatch(item ->
                sameService(item.getService(), service) && item.getCharge() == charge);
        if (duplicate) {
            throw new IllegalArgumentException("Usługa „" + service.getName()
                    + "” z tym sposobem rozliczenia jest już na umowie; zmień jej ilość.");
        }
        ContractItem item = new ContractItem(service, currentPrice.getUnitPrice(), quantity, charge);
        items.add(item);
        return item;
    }

    public void changeItemQuantity(ContractItem item, int newQuantity) {
        requireOwnItem(item).changeQuantity(newQuantity);
    }

    public void removeItem(ContractItem item) {
        items.remove(requireOwnItem(item));
    }

    /** Suma pozycji dodatkowo płatnych. */
    public BigDecimal extrasAmount() {
        return items.stream()
                .map(ContractItem::subtotal)
                .reduce(BigDecimal.ZERO.setScale(MoneyRules.SCALE), BigDecimal::add);
    }

    /** Należność za umowę: cena bazowa + dodatkowo płatne pozycje. */
    public BigDecimal totalAmount() {
        return basePrice.add(extrasAmount());
    }

    // --- Odczyt ---

    public String getNumber() {
        return number;
    }

    public TravelAgency getAgency() {
        return agency;
    }

    public Person getClient() {
        return client;
    }

    public HolidayType getHolidayType() {
        return holidayType;
    }

    public TravelPeriod getPeriod() {
        return period;
    }

    public String getPlace() {
        return place;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public List<Person> getCompanions() {
        return Collections.unmodifiableList(companions);
    }

    public List<ContractItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    // --- Pomocnicze ---

    private boolean isCompanion(Person person) {
        return companions.stream().anyMatch(existing -> samePerson(existing, person));
    }

    private ContractItem requireOwnItem(ContractItem item) {
        if (item == null || items.stream().noneMatch(existing -> existing == item)) {
            throw new IllegalArgumentException("Ta pozycja nie należy do umowy " + number + ".");
        }
        return item;
    }

    /**
     * Osoby zapisane w bazie porównujemy po identyfikatorze, nowe obiekty po referencji.
     * Dwie różne osoby o tym samym imieniu i nazwisku są więc rozróżniane.
     */
    private static boolean samePerson(Person a, Person b) {
        if (a == b) {
            return true;
        }
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    private static boolean sameService(TravelService a, TravelService b) {
        if (a == b) {
            return true;
        }
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    private static <T> T required(T value, String label) {
        if (value == null) {
            throw new IllegalArgumentException("Pole „" + label + "” jest wymagane.");
        }
        return value;
    }

    @Override
    public String toString() {
        return "TravelContract[" + number + ", " + Objects.toString(holidayType) + "]";
    }
}

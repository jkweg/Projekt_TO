package pl.agh.to.biuropodrozy.contract;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.hibernate.annotations.ColumnDefault;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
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
 * Należność nie jest zapisywana w bazie: zawsze wynika z ceny bazowej i pozycji,
 * więc nie może się z nimi rozjechać.
 *
 * <p>Umowa wycieczkowca ma portfel pasażera: kwotę, z której pokrywane są usługi dodatkowo płatne.
 * Wartość ponad portfel klient dopłaca, więc należność = cena bazowa + dopłata ponad portfel
 * ({@link #surcharge()}). Portfel także nie jest zapisywany jako suma: zapisana jest tylko jego wysokość.
 *
 * <p>Księgowość rejestruje wpłaty klienta ({@link Payment}). Saldo i status rozliczenia wynikają
 * z należności i sumy wpłat, więc nie są zapisywane w bazie.
 *
 * <p>Usługi z kategorią podlegają regułom oferty formy wypoczynku (tabela opcji z m2, {@link OfferRule}).
 * Pojedynczą pozycję sprawdza {@link #addItem}, a całą umowę (limity w cenie, wymagane usługi
 * dynamicznego pakietu) {@link #checkOffer()}, który wywołują serwis i import CSV po złożeniu umowy.
 */
@Entity
@Table(name = "travel_contract",
        uniqueConstraints = @UniqueConstraint(name = "uk_travel_contract_number", columnNames = "contract_number"),
        check = {
                @CheckConstraint(name = "ck_travel_contract_dates", constraint = "end_date >= start_date"),
                @CheckConstraint(name = "ck_travel_contract_base_price", constraint = "base_price >= 0"),
                @CheckConstraint(name = "ck_travel_contract_wallet", constraint = "passenger_wallet >= 0")
        })
public class TravelContract {

    public static final int NUMBER_MAX_LENGTH = 50;
    public static final int PLACE_MAX_LENGTH = 150;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_number", nullable = false, length = NUMBER_MAX_LENGTH)
    private String number;

    @ManyToOne(optional = false)
    @JoinColumn(name = "agency_id", nullable = false)
    private TravelAgency agency;

    @ManyToOne(optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Person client;

    @Enumerated(EnumType.STRING)
    @Column(name = "holiday_type", nullable = false, length = 30)
    private HolidayType holidayType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, length = PLACE_MAX_LENGTH)
    private String place;

    @Column(name = "base_price", nullable = false, precision = MoneyRules.PRECISION, scale = MoneyRules.SCALE)
    private BigDecimal basePrice;

    /**
     * Portfel pasażera: kwota dostępna na usługi dodatkowo płatne (tylko wycieczkowiec, np. 1000 zł).
     * Domyślnie 0, więc umowy z m1 i umowy innych form wypoczynku nie mają portfela.
     */
    @Column(name = "passenger_wallet", nullable = false, precision = MoneyRules.PRECISION, scale = MoneyRules.SCALE)
    @ColumnDefault("0")
    private BigDecimal passengerWallet = BigDecimal.ZERO.setScale(MoneyRules.SCALE);

    /**
     * Tabela łącząca contract_companion; para (umowa, osoba) jest unikalna.
     * Zbiór, a nie lista z kolumną kolejności: zmiana składu lub kolejności osób nie przepisuje
     * wierszy pozycja po pozycji, więc nie narusza unikalności pary. Po odczycie z bazy osoby
     * są uporządkowane alfabetycznie; w pamięci zachowują kolejność dodania.
     */
    @ManyToMany
    @JoinTable(name = "contract_companion",
            joinColumns = @JoinColumn(name = "contract_id"),
            inverseJoinColumns = @JoinColumn(name = "person_id"),
            uniqueConstraints = @UniqueConstraint(name = "uk_contract_companion",
                    columnNames = {"contract_id", "person_id"}))
    @OrderBy("lastName ASC, firstName ASC, id ASC")
    private Set<Person> companions = new LinkedHashSet<>();

    /**
     * Pozycje żyją tylko w umowie: zapis i usunięcie umowy obejmuje jej pozycje.
     * Zbiór, bo umowa jest wczytywana razem z osobami towarzyszącymi w jednym zapytaniu;
     * lista bez kolumny kolejności powtarzałaby wtedy pozycje dla każdej osoby.
     */
    @OneToMany(mappedBy = "contract", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private Set<ContractItem> items = new LinkedHashSet<>();

    /** Wpłaty klienta; żyją tylko w umowie, tak jak jej pozycje. */
    @OneToMany(mappedBy = "contract", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("paidOn ASC, id ASC")
    private Set<Payment> payments = new LinkedHashSet<>();

    /** Wymagany przez JPA. */
    protected TravelContract() {
    }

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
        this.number = validNumber(newNumber);
    }

    /**
     * Numer umowy po walidacji (bez skrajnych spacji). Pozwala sprawdzić unikalność numeru
     * przed zmianą zarządzanej encji.
     */
    public static String validNumber(String number) {
        return TextRules.requireText(number, "Numer umowy", NUMBER_MAX_LENGTH);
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
        required(newPeriod, "Termin");
        this.startDate = newPeriod.startDate();
        this.endDate = newPeriod.endDate();
    }

    public void changePlace(String newPlace) {
        this.place = TextRules.requireText(newPlace, "Miejsce", PLACE_MAX_LENGTH);
    }

    public void changeBasePrice(BigDecimal newBasePrice) {
        this.basePrice = MoneyRules.requireNonNegativeAmount(newBasePrice, "Cena bazowa");
    }

    /**
     * Ustala wysokość portfela pasażera. Brak wartości oznacza 0. Czy portfel w ogóle może być
     * na umowie danej formy wypoczynku, sprawdza {@link #checkOffer()}.
     */
    public void changePassengerWallet(BigDecimal newWallet) {
        this.passengerWallet = newWallet == null
                ? BigDecimal.ZERO.setScale(MoneyRules.SCALE)
                : MoneyRules.requireNonNegativeAmount(newWallet, "Portfel pasażera");
    }

    // --- Uczestnicy ---

    public void addCompanion(Person companion) {
        required(companion, "Osoba towarzysząca");
        if (sameEntity(companion, client, Person::getId)) {
            throw new IllegalArgumentException(companion.fullName()
                    + " podpisuje tę umowę i nie może być jednocześnie osobą towarzyszącą.");
        }
        if (isCompanion(companion)) {
            throw new IllegalArgumentException(companion.fullName()
                    + " jest już osobą towarzyszącą w tej umowie.");
        }
        companions.add(companion);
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

    /**
     * Ustala jednocześnie klienta i osoby towarzyszące (edycja umowy). Pozwala np. zamienić role
     * klienta i osoby towarzyszącej. Przy błędzie klient i lista osób zostają bez zmian.
     */
    public void changeParticipants(Person newClient, List<Person> newCompanions) {
        required(newClient, "Klient");
        Person previousClient = client;
        List<Person> previousCompanions = List.copyOf(companions);
        companions.clear();
        try {
            this.client = newClient;
            replaceCompanions(newCompanions);
        } catch (RuntimeException e) {
            this.client = previousClient;
            companions.clear();
            companions.addAll(previousCompanions);
            throw e;
        }
    }

    public boolean isSolo() {
        return companions.isEmpty();
    }

    // --- Pozycje i należność ---

    /**
     * Dodaje usługę po cenie obowiązującej teraz w cenniku. Cena jest kopiowana do pozycji,
     * więc późniejsza zmiana cennika nie zmienia tej umowy.
     */
    public ContractItem addItem(PriceListEntry currentPrice, int quantity, ItemCharge charge) {
        required(currentPrice, "Pozycja cennika");
        TravelService service = currentPrice.getService();
        requireNoItem(service, charge);
        requireAllowedByOffer(service, charge);
        ContractItem item = new ContractItem(this, service, currentPrice.getUnitPrice(), quantity, charge);
        items.add(item);
        return item;
    }

    /**
     * Odtwarza pozycję zawartej wcześniej umowy z zapamiętaną nazwą usługi i ceną uzgodnioną
     * (np. przy imporcie danych z CSV). Nowe zamówienia dodaje się przez {@link #addItem},
     * które zawsze pobiera cenę z bieżącego cennika.
     */
    public ContractItem restoreItem(TravelService service, String serviceName, BigDecimal agreedUnitPrice,
                                    int quantity, ItemCharge charge) {
        required(service, "Usługa");
        requireNoItem(service, charge);
        ContractItem item = new ContractItem(this, service, serviceName, agreedUnitPrice, quantity, charge);
        items.add(item);
        return item;
    }

    /**
     * Sprawdza całą umowę względem oferty jej formy wypoczynku: każda pozycja usługi z kategorią
     * musi być zgodna z regułą (np. masaż nie bywa „w cenie” na All Inclusive), liczba sztuk w cenie
     * nie może przekraczać dziennego limitu na osobę (przekąski i drinki na wycieczkowcu),
     * a dynamiczny pakiet musi zawierać co najmniej jedną usługę. Usługi bez kategorii (jak w m1)
     * nie podlegają regułom. Metoda nic nie zmienia; przy naruszeniu zgłasza wyjątek z opisem.
     */
    public void checkOffer() {
        if (passengerWallet.signum() > 0 && !holidayType.hasPassengerWallet()) {
            throw new IllegalArgumentException("Portfel pasażera jest dostępny tylko w formie wypoczynku „"
                    + HolidayType.CRUISE.displayName() + "”, a umowa ma formę „" + holidayType.displayName() + "”.");
        }
        if (holidayType.requiresOrderedService() && items.isEmpty()) {
            throw new IllegalArgumentException(holidayType.displayName()
                    + " wymaga zamówienia co najmniej jednej usługi.");
        }
        Map<ServiceCategory, Integer> includedByCategory = new EnumMap<>(ServiceCategory.class);
        for (ContractItem item : items) {
            TravelService service = item.getService();
            requireAllowedByOffer(service, item.getCharge());
            if (service.isClassified() && item.isIncludedInPrice()) {
                includedByCategory.merge(service.getCategory(), item.getQuantity(), Integer::sum);
            }
        }
        int participants = participantsCount();
        long days = getPeriod().days();
        includedByCategory.forEach((category, included) -> {
            OfferRule rule = holidayType.ruleFor(category);
            if (rule.hasIncludedLimit() && included > rule.includedLimit(days, participants)) {
                throw new IllegalArgumentException("Kategoria „" + category.displayName() + "”: w cenie jest "
                        + included + " szt., a limit wynosi " + rule.includedLimit(days, participants)
                        + " (" + rule.perPersonPerDay() + " dziennie na osobę × " + days + " dni × "
                        + participants + " os.). Nadwyżkę dolicz jako dodatkowo płatną.");
            }
        });
    }

    private void requireAllowedByOffer(TravelService service, ItemCharge charge) {
        if (!service.isClassified()) {
            return;
        }
        ServiceCategory category = service.getCategory();
        OfferRule rule = holidayType.ruleFor(category);
        String subject = "Usługa „" + service.getName() + "” (" + category.displayName() + ")";
        if (!rule.isAvailable()) {
            throw new IllegalArgumentException(subject + " nie jest dostępna w formie wypoczynku „"
                    + holidayType.displayName() + "”.");
        }
        if (!rule.allows(charge)) {
            throw new IllegalArgumentException(subject + (charge == ItemCharge.EXTRA
                    ? " jest w formie wypoczynku „" + holidayType.displayName()
                    + "” zawsze w cenie i nie może być dodatkowo płatna."
                    : " nie może być wliczona w cenę w formie wypoczynku „" + holidayType.displayName()
                    + "” (reguła: " + rule.description() + ")."));
        }
    }

    /** Liczba uczestników: klient i osoby towarzyszące. */
    public int participantsCount() {
        return 1 + companions.size();
    }

    private void requireNoItem(TravelService service, ItemCharge charge) {
        if (findItem(service, charge) != null) {
            throw new IllegalArgumentException("Usługa „" + service.getName()
                    + "” z tym sposobem rozliczenia jest już na umowie; zmień jej ilość.");
        }
    }

    /**
     * Zwraca pozycję tej usługi z danym sposobem rozliczenia albo {@code null}, jeśli jej nie ma.
     */
    public ContractItem findItem(TravelService service, ItemCharge charge) {
        return items.stream()
                .filter(item -> sameEntity(item.getService(), service, TravelService::getId) && item.getCharge() == charge)
                .findFirst()
                .orElse(null);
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

    /** Część dodatkowo płatnych pozycji, którą pokrywa portfel pasażera (nie więcej niż portfel). */
    public BigDecimal walletUsed() {
        return passengerWallet.min(extrasAmount());
    }

    /** Kwota portfela, która nie została wykorzystana. */
    public BigDecimal walletRemaining() {
        return passengerWallet.subtract(walletUsed());
    }

    /** Dopłata klienta: dodatkowo płatne pozycje ponad portfel pasażera. */
    public BigDecimal surcharge() {
        return extrasAmount().subtract(walletUsed());
    }

    /**
     * Należność za umowę: cena bazowa + dopłata. Bez portfela (0 zł) jest to cena bazowa
     * plus wszystkie dodatkowo płatne pozycje, jak w m1.
     */
    public BigDecimal totalAmount() {
        return basePrice.add(surcharge());
    }

    // --- Wpłaty i rozliczenie ---

    /** Rejestruje wpłatę klienta. Wpłata może przekroczyć należność (powstaje nadpłata). */
    public Payment recordPayment(BigDecimal amount, LocalDate paidOn, String description) {
        Payment payment = new Payment(this, amount, paidOn, description);
        payments.add(payment);
        return payment;
    }

    /** Usuwa błędnie zaksięgowaną wpłatę. */
    public void removePayment(Payment payment) {
        if (payment == null || payments.stream().noneMatch(existing -> existing == payment)) {
            throw new IllegalArgumentException("Ta wpłata nie należy do umowy " + number + ".");
        }
        payments.remove(payment);
    }

    /** Suma zaksięgowanych wpłat. */
    public BigDecimal totalPaid() {
        return payments.stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO.setScale(MoneyRules.SCALE), BigDecimal::add);
    }

    /** Saldo do zapłaty: należność minus wpłaty; wartość ujemna oznacza nadpłatę. */
    public BigDecimal balance() {
        return totalAmount().subtract(totalPaid());
    }

    public PaymentStatus paymentStatus() {
        int balanceSign = balance().signum();
        if (balanceSign < 0) {
            return PaymentStatus.OVERPAID;
        }
        if (balanceSign == 0) {
            return PaymentStatus.PAID;
        }
        return payments.isEmpty() ? PaymentStatus.UNPAID : PaymentStatus.PARTIAL;
    }

    // --- Odczyt ---

    public Long getId() {
        return id;
    }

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
        return new TravelPeriod(startDate, endDate);
    }

    public String getPlace() {
        return place;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public BigDecimal getPassengerWallet() {
        return passengerWallet;
    }

    public List<Person> getCompanions() {
        return List.copyOf(companions);
    }

    public List<ContractItem> getItems() {
        return List.copyOf(items);
    }

    public List<Payment> getPayments() {
        return List.copyOf(payments);
    }

    // --- Pomocnicze ---

    private boolean isCompanion(Person person) {
        return companions.stream().anyMatch(existing -> sameEntity(existing, person, Person::getId));
    }

    private ContractItem requireOwnItem(ContractItem item) {
        if (item == null || items.stream().noneMatch(existing -> existing == item)) {
            throw new IllegalArgumentException("Ta pozycja nie należy do umowy " + number + ".");
        }
        return item;
    }

    /**
     * Encje zapisane w bazie porównujemy po identyfikatorze (ta sama osoba lub usługa może być
     * wczytana jako dwa różne obiekty), nowe obiekty po referencji. Dwie różne osoby o tym samym
     * imieniu i nazwisku są więc rozróżniane.
     */
    private static <T> boolean sameEntity(T a, T b, Function<T, Long> idOf) {
        if (a == b) {
            return true;
        }
        return a != null && b != null && idOf.apply(a) != null && idOf.apply(a).equals(idOf.apply(b));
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

package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.person.PersonRepository;
import pl.agh.to.biuropodrozy.person.PersonService;

/**
 * Zapis umów w bazie. Test nie działa w transakcji testowej: każda operacja serwisu jest
 * zatwierdzana, a {@link ContractService#get} wczytuje umowę w nowym kontekście, czyli z bazy.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ContractServiceIntegrationTest {

    private static final LocalDate JULY_10 = LocalDate.of(2027, 7, 10);
    private static final LocalDate JULY_17 = LocalDate.of(2027, 7, 17);

    @Autowired
    private ContractService contracts;

    @Autowired
    private TravelContractRepository contractRepository;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private Long agencyId;
    private Long annaId;
    private Long janId;
    private Long piotrId;
    private Long ewaId;
    private Long fitnessId;
    private Long tripId;
    private Long massageId;
    private Long unpricedServiceId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        agencyId = agencies.create("Słoneczne Podróże").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        janId = people.create("Jan", "Kowalski").getId();
        piotrId = people.create("Piotr", "Nowak").getId();
        ewaId = people.create("Ewa", "Zielińska").getId();
        fitnessId = catalog.createService("Fitness").getId();
        tripId = catalog.createService("Wycieczka do Gdańska").getId();
        massageId = catalog.createService("Masaż").getId();
        unpricedServiceId = catalog.createService("Nocleg w porcie").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(tripId, new BigDecimal("150"));
        catalog.setPrice(massageId, new BigDecimal("120"));
    }

    /** Umowa z przykładu: rejs, Anna z Janem, wycieczka w cenie i dwa płatne wejścia na fitness. */
    private ContractDraft exampleDraft(String number) {
        return new ContractDraft(number, agencyId, annaId, HolidayType.CRUISE, JULY_10, JULY_17, "Gdynia",
                new BigDecimal("2400"), List.of(janId), exampleItems());
    }

    private List<ItemLine> exampleItems() {
        return List.of(new ItemLine(tripId, 1, ItemCharge.INCLUDED), new ItemLine(fitnessId, 2, ItemCharge.EXTRA));
    }

    private ContractDraft draftWith(String number, Long clientId, List<Long> companionIds, List<ItemLine> items) {
        return new ContractDraft(number, agencyId, clientId, HolidayType.CRUISE, JULY_10, JULY_17, "Gdynia",
                new BigDecimal("2400"), companionIds, items);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    // --- Ponowny odczyt z bazy i ceny historyczne ---

    @Test
    void createdContractIsReadBackFromDatabaseWithParticipantsItemsAndTotal() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();

        TravelContract stored = contracts.get(id);

        assertThat(stored.getNumber()).isEqualTo("M1/001");
        assertThat(stored.getAgency().getName()).isEqualTo("Słoneczne Podróże");
        assertThat(stored.getHolidayType()).isEqualTo(HolidayType.CRUISE);
        assertThat(stored.getPeriod()).isEqualTo(new TravelPeriod(JULY_10, JULY_17));
        assertThat(stored.getPlace()).isEqualTo("Gdynia");
        assertThat(stored.getClient().fullName()).isEqualTo("Anna Kowalska");
        assertThat(stored.getCompanions()).extracting(Person::fullName).containsExactly("Jan Kowalski");
        assertThat(stored.getItems())
                .extracting(ContractItem::getServiceName, ContractItem::getQuantity,
                        ContractItem::getAgreedUnitPrice, ContractItem::getCharge)
                .containsExactly(
                        tuple("Wycieczka do Gdańska", 1, new BigDecimal("150.00"), ItemCharge.INCLUDED),
                        tuple("Fitness", 2, new BigDecimal("50.00"), ItemCharge.EXTRA));
        // Usługa z katalogu jest wczytana razem z pozycją, więc jest dostępna poza transakcją.
        assertThat(stored.getItems()).extracting(item -> item.getService().getName())
                .containsExactly("Wycieczka do Gdańska", "Fitness");
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void catalogPriceRiseFrom50To80DoesNotChangeStoredContract() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();

        catalog.setPrice(fitnessId, new BigDecimal("80"));

        TravelContract stored = contracts.get(id);
        assertThat(catalog.findCurrentPrice(fitnessId).orElseThrow().getUnitPrice())
                .isEqualTo(new BigDecimal("80.00"));
        assertThat(stored.getItems().get(1).getAgreedUnitPrice())
                .isEqualTo(new BigDecimal("50.00"));
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2500.00"));

        // Nowa umowa pobiera cenę obowiązującą teraz: 2400 + 2 × 80.
        Long newId = contracts.create(exampleDraft("M1/002")).getId();
        assertThat(contracts.get(newId).totalAmount()).isEqualTo(new BigDecimal("2560.00"));
    }

    @Test
    void removingServiceFromPriceListKeepsConcludedContractUnchanged() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();

        catalog.removePrice(fitnessId);

        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    // --- Odczyt umów z kilkoma osobami towarzyszącymi i pozycjami ---

    @Test
    void contractWithSeveralCompanionsAndItemsIsReadWithoutDuplicatedItems() {
        Long id = contracts.create(draftWith("M1/001", annaId, List.of(janId, piotrId), exampleItems())).getId();

        TravelContract byId = contracts.get(id);
        assertThat(byId.getCompanions()).extracting(Person::fullName)
                .containsExactly("Jan Kowalski", "Piotr Nowak");
        assertThat(byId.getItems()).extracting(ContractItem::getServiceName)
                .containsExactly("Wycieczka do Gdańska", "Fitness");
        assertThat(byId.totalAmount()).isEqualTo(new BigDecimal("2500.00"));

        TravelContract fromList = contracts.findAll().get(0);
        assertThat(fromList.getCompanions()).hasSize(2);
        assertThat(fromList.getItems()).hasSize(2);
        assertThat(fromList.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
    }

    @Test
    void severalContractsWithManyCompanionsAreListedWithCorrectTotals() {
        contracts.create(draftWith("M1/001", annaId, List.of(janId, piotrId, ewaId), exampleItems()));
        contracts.create(draftWith("M1/002", janId, List.of(annaId, ewaId),
                List.of(new ItemLine(fitnessId, 1, ItemCharge.EXTRA), new ItemLine(massageId, 2, ItemCharge.EXTRA))));

        List<TravelContract> all = contracts.findAll();

        assertThat(all).extracting(TravelContract::getNumber).containsExactly("M1/001", "M1/002");
        assertThat(all).extracting(contract -> contract.getItems().size()).containsExactly(2, 2);
        assertThat(all).extracting(contract -> contract.getCompanions().size()).containsExactly(3, 2);
        // 2400 + 2 × 50 oraz 2400 + 50 + 2 × 120
        assertThat(all).extracting(TravelContract::totalAmount)
                .containsExactly(new BigDecimal("2500.00"), new BigDecimal("2690.00"));
    }

    // --- Edycja składu osób towarzyszących ---

    @Test
    void reorderingCompanionsIsSavedWithoutConstraintViolation() {
        Long id = contracts.create(draftWith("M1/001", annaId, List.of(janId, piotrId), exampleItems())).getId();

        contracts.update(id, draftWith("M1/001", annaId, List.of(piotrId, janId), exampleItems()));

        TravelContract stored = contracts.get(id);
        assertThat(stored.getCompanions()).extracting(Person::getId).containsExactlyInAnyOrder(janId, piotrId);
        assertThat(stored.getItems()).hasSize(2);
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(count("contract_companion")).isEqualTo(2);
    }

    @Test
    void removingFirstCompanionFromListIsSavedWithoutConstraintViolation() {
        Long id = contracts.create(draftWith("M1/001", annaId, List.of(janId, piotrId, ewaId), exampleItems())).getId();

        contracts.update(id, draftWith("M1/001", annaId, List.of(piotrId, ewaId), exampleItems()));

        TravelContract stored = contracts.get(id);
        assertThat(stored.getCompanions()).extracting(Person::fullName)
                .containsExactly("Piotr Nowak", "Ewa Zielińska");
        assertThat(count("contract_companion")).isEqualTo(2);
        assertThat(jdbc.queryForList("select person_id from contract_companion order by person_id", Long.class))
                .containsExactly(piotrId, ewaId);
    }

    // --- Unikalny numer ---

    @Test
    void duplicateNumberIsRejectedWithReadableMessage() {
        Long firstId = contracts.create(exampleDraft("M1/001")).getId();
        Long secondId = contracts.create(exampleDraft("M1/002")).getId();

        assertThatThrownBy(() -> contracts.create(exampleDraft("  m1/001 ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Umowa o numerze „m1/001” już istnieje.");
        assertThatThrownBy(() -> contracts.update(secondId, exampleDraft("M1/001")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("już istnieje");

        assertThat(count("travel_contract")).isEqualTo(2);
        assertThat(contracts.get(secondId).getNumber()).isEqualTo("M1/002");
        // Zapis umowy z jej własnym numerem nie jest duplikatem.
        assertThat(contracts.update(firstId, exampleDraft("M1/001")).getNumber()).isEqualTo("M1/001");
    }

    @Test
    void databaseItselfEnforcesUniqueContractNumber() {
        contracts.create(exampleDraft("M1/001"));
        TravelContract duplicate = new TravelContract("M1/001", agencies.get(agencyId), people.get(piotrId),
                HolidayType.ALL_INCLUSIVE, new TravelPeriod(JULY_10, JULY_17), "Hurghada",
                new BigDecimal("3000"));

        // Zapis z pominięciem serwisu: ograniczenie uk_travel_contract_number w bazie i tak go odrzuca.
        assertThatThrownBy(() -> contractRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("travel_contract")).isEqualTo(1);
    }

    // --- Błąd przy edycji wycofuje całą zmianę ---

    @Test
    void invalidItemDuringEditRollsBackWholeChangeInDatabase() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();
        ContractDraft invalidEdit = new ContractDraft("M1/999", agencyId, annaId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Sopot", new BigDecimal("1000"),
                List.of(piotrId),
                List.of(new ItemLine(tripId, 1, ItemCharge.INCLUDED),
                        new ItemLine(massageId, 1, ItemCharge.EXTRA),
                        new ItemLine(fitnessId, 0, ItemCharge.EXTRA)));

        assertThatThrownBy(() -> contracts.update(id, invalidEdit))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ilość");

        assertStoredExampleContractUnchanged(id);
    }

    @Test
    void unpricedServiceOrMissingCompanionDuringEditRollsBackWholeChange() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();

        ContractDraft withUnpricedService = draftWith("M1/999", annaId, List.of(piotrId),
                List.of(new ItemLine(unpricedServiceId, 1, ItemCharge.EXTRA)));
        assertThatThrownBy(() -> contracts.update(id, withUnpricedService))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nie ma ceny w cenniku");
        assertStoredExampleContractUnchanged(id);

        ContractDraft withMissingCompanion = draftWith("M1/999", annaId, List.of(999_999L), exampleItems());
        assertThatThrownBy(() -> contracts.update(id, withMissingCompanion))
                .isInstanceOf(NotFoundException.class);
        assertStoredExampleContractUnchanged(id);
    }

    private void assertStoredExampleContractUnchanged(Long id) {
        TravelContract stored = contracts.get(id);
        assertThat(stored.getNumber()).isEqualTo("M1/001");
        assertThat(stored.getHolidayType()).isEqualTo(HolidayType.CRUISE);
        assertThat(stored.getPlace()).isEqualTo("Gdynia");
        assertThat(stored.getPeriod()).isEqualTo(new TravelPeriod(JULY_10, JULY_17));
        assertThat(stored.getBasePrice()).isEqualTo(new BigDecimal("2400.00"));
        assertThat(stored.getCompanions()).extracting(Person::getId).containsExactly(janId);
        assertThat(stored.getItems()).extracting(ContractItem::getServiceName, ContractItem::getQuantity)
                .containsExactly(tuple("Wycieczka do Gdańska", 1), tuple("Fitness", 2));
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(count("contract_item")).isEqualTo(2);
        assertThat(count("contract_companion")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from travel_contract where contract_number = 'M1/999'", Integer.class)).isZero();
    }

    @Test
    void invalidNewContractIsNotSavedAtAll() {
        ContractDraft invalid = draftWith("M1/001", annaId, List.of(janId),
                List.of(new ItemLine(fitnessId, 2, ItemCharge.EXTRA), new ItemLine(unpricedServiceId, 1, ItemCharge.EXTRA)));

        assertThatThrownBy(() -> contracts.create(invalid)).isInstanceOf(IllegalArgumentException.class);

        assertThat(count("travel_contract")).isZero();
        assertThat(count("contract_item")).isZero();
        assertThat(count("contract_companion")).isZero();
    }

    // --- Edycja poprawna ---

    @Test
    void editKeepsAgreedPricesSwapsRolesAndPricesNewItemsFromCurrentCatalog() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();
        catalog.setPrice(fitnessId, new BigDecimal("80"));

        // Nowy termin, Jan zostaje klientem, Anna osobą towarzyszącą, więcej fitnessu i nowy masaż.
        contracts.update(id, new ContractDraft("M1/001", agencyId, janId, HolidayType.CRUISE,
                LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 8), "Gdynia", new BigDecimal("2400"),
                List.of(annaId),
                List.of(new ItemLine(tripId, 1, ItemCharge.INCLUDED),
                        new ItemLine(fitnessId, 3, ItemCharge.EXTRA),
                        new ItemLine(massageId, 1, ItemCharge.EXTRA))));

        TravelContract stored = contracts.get(id);
        assertThat(stored.getClient().getId()).isEqualTo(janId);
        assertThat(stored.getCompanions()).extracting(Person::getId).containsExactly(annaId);
        assertThat(stored.getPeriod().startDate()).isEqualTo(LocalDate.of(2027, 8, 1));
        assertThat(stored.getItems())
                .extracting(ContractItem::getServiceName, ContractItem::getQuantity, ContractItem::getAgreedUnitPrice)
                .containsExactly(
                        tuple("Wycieczka do Gdańska", 1, new BigDecimal("150.00")),
                        tuple("Fitness", 3, new BigDecimal("50.00")),
                        tuple("Masaż", 1, new BigDecimal("120.00")));
        // 2400 + 3 × 50 (cena uzgodniona) + 120 (cena bieżąca nowej pozycji)
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2670.00"));
    }

    @Test
    void editRemovesItemsAndCompanionsOmittedFromForm() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();

        contracts.update(id, draftWith("M1/001", annaId, List.of(), List.of()));

        TravelContract stored = contracts.get(id);
        assertThat(stored.isSolo()).isTrue();
        assertThat(stored.getItems()).isEmpty();
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
        assertThat(count("contract_item")).isZero();
        assertThat(count("contract_companion")).isZero();
    }

    // --- Usunięcie umowy ---

    @Test
    void deletingContractRemovesItemsAndParticipantLinksButKeepsPeopleServicesAndAgency() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();
        assertThat(count("contract_item")).isEqualTo(2);
        assertThat(count("contract_companion")).isEqualTo(1);

        contracts.delete(id);

        assertThat(count("travel_contract")).isZero();
        assertThat(count("contract_item")).isZero();
        assertThat(count("contract_companion")).isZero();
        assertThat(people.findAll()).extracting(Person::getId).contains(annaId, janId);
        assertThat(catalog.getService(fitnessId).getName()).isEqualTo("Fitness");
        assertThat(catalog.findCurrentPrice(fitnessId)).isPresent();
        assertThat(agencies.get(agencyId).getName()).isEqualTo("Słoneczne Podróże");
        assertThatThrownBy(() -> contracts.get(id)).isInstanceOf(NotFoundException.class);
    }

    // --- Blokada usuwania danych użytych w umowie ---

    @Test
    void agencyPeopleAndServiceUsedByContractCannotBeDeleted() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();

        assertThatThrownBy(() -> agencies.delete(agencyId))
                .isInstanceOf(EntityInUseException.class)
                .hasMessage("Nie można usunąć: biuro „Słoneczne Podróże” występuje w umowach: M1/001."
                        + " Najpierw zmień lub usuń te umowy.");
        assertThatThrownBy(() -> people.delete(annaId))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("osoba „Anna Kowalska”").hasMessageContaining("M1/001");
        assertThatThrownBy(() -> people.delete(janId))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("osoba „Jan Kowalski”");
        assertThatThrownBy(() -> catalog.deleteService(fitnessId))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("usługa „Fitness”");

        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2500.00"));

        // Dane, które nie są w żadnej umowie, można usuwać.
        people.delete(piotrId);
        catalog.deleteService(massageId);

        // Po usunięciu umowy blokada znika.
        contracts.delete(id);
        people.delete(janId);
        catalog.deleteService(fitnessId);
        agencies.delete(agencyId);
        assertThat(count("travel_agency")).isZero();
    }

    @Test
    void personSharedByTwoContractsListsBothNumbers() {
        contracts.create(exampleDraft("M1/001"));
        contracts.create(draftWith("M1/002", piotrId, List.of(annaId), List.of()));

        assertThatThrownBy(() -> people.delete(annaId))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("M1/001, M1/002");
    }

    // --- Ta sama osoba wczytana z bazy jako osobny obiekt ---

    @Test
    void samePersonLoadedFromDatabaseAsSeparateObjectIsRecognizedById() {
        Long id = contracts.create(exampleDraft("M1/001")).getId();
        TravelContract stored = contracts.get(id);
        Person annaLoadedAgain = personRepository.findById(annaId).orElseThrow();
        Person janLoadedAgain = personRepository.findById(janId).orElseThrow();

        // Różne obiekty w pamięci, ta sama osoba w bazie: porównanie musi iść po identyfikatorze.
        assertThat(annaLoadedAgain).isNotSameAs(stored.getClient());
        assertThat(janLoadedAgain).isNotSameAs(stored.getCompanions().get(0));

        assertThatThrownBy(() -> stored.addCompanion(annaLoadedAgain))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("podpisuje tę umowę");
        assertThatThrownBy(() -> stored.addCompanion(janLoadedAgain))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("jest już osobą towarzyszącą");
        assertThatThrownBy(() -> stored.changeClient(janLoadedAgain))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(stored.getClient().getId()).isEqualTo(annaId);
        assertThat(stored.getCompanions()).extracting(Person::getId).containsExactly(janId);
    }

    @Test
    void clientListedAlsoAsCompanionOrDuplicateCompanionIsRejectedByService() {
        assertThatThrownBy(() -> contracts.create(draftWith("M1/001", annaId, List.of(annaId), List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> contracts.create(draftWith("M1/001", annaId, List.of(janId, janId), List.of())))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(count("travel_contract")).isZero();
    }

    // --- Pozostałe reguły ---

    @Test
    void soloContractIsStoredWithoutCompanions() {
        Long id = contracts.create(draftWith("M1/001", annaId, List.of(), List.of())).getId();

        TravelContract stored = contracts.get(id);
        assertThat(stored.isSolo()).isTrue();
        assertThat(stored.getClient().fullName()).isEqualTo("Anna Kowalska");
        assertThat(stored.getCompanions()).isEmpty();
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
    }

    @Test
    void listContainsAllContractsSortedByNumberWithDetailsReadableOutsideTransaction() {
        contracts.create(draftWith("M1/002", piotrId, List.of(annaId), List.of()));
        contracts.create(exampleDraft("M1/001"));

        List<TravelContract> all = contracts.findAll();

        assertThat(all).extracting(TravelContract::getNumber).containsExactly("M1/001", "M1/002");
        assertThat(all.get(0).getCompanions()).extracting(Person::fullName).containsExactly("Jan Kowalski");
        assertThat(all.get(0).totalAmount()).isEqualTo(new BigDecimal("2500.00"));
        assertThat(all.get(1).getClient().fullName()).isEqualTo("Piotr Nowak");
        assertThat(all.get(1).getCompanions()).extracting(Person::fullName).containsExactly("Anna Kowalska");
    }

    @Test
    void missingOrInvalidReferencesAreRejectedWithReadableMessages() {
        ContractDraft noAgency = new ContractDraft("M1/001", null, annaId, HolidayType.CRUISE, JULY_10, JULY_17,
                "Gdynia", new BigDecimal("2400"), List.of(), List.of());
        ContractDraft unknownClient = draftWith("M1/001", 999_999L, List.of(), List.of());
        ContractDraft endBeforeStart = new ContractDraft("M1/001", agencyId, annaId, HolidayType.CRUISE,
                JULY_17, JULY_10, "Gdynia", new BigDecimal("2400"), List.of(), List.of());
        ContractDraft sameLineTwice = draftWith("M1/001", annaId, List.of(),
                List.of(new ItemLine(fitnessId, 1, ItemCharge.EXTRA), new ItemLine(fitnessId, 2, ItemCharge.EXTRA)));

        assertThatThrownBy(() -> contracts.create(noAgency)).hasMessage("Pole „Biuro podróży” jest wymagane.");
        assertThatThrownBy(() -> contracts.create(unknownClient)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> contracts.create(endBeforeStart)).hasMessageContaining("nie może być wcześniejsza");
        assertThatThrownBy(() -> contracts.create(sameLineTwice)).hasMessageContaining("dwa razy");

        assertThat(count("travel_contract")).isZero();
    }

    // --- Ograniczenia bazy i brak zapisanej sumy ---

    @Test
    void databaseChecksQuantityAndPricesAndDoesNotStoreTotal() {
        contracts.create(exampleDraft("M1/001"));

        assertThatThrownBy(() -> jdbc.update("update contract_item set quantity = 0"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update contract_item set agreed_unit_price = -1"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update travel_contract set end_date = dateadd(day, -1, start_date)"))
                .isInstanceOf(DataIntegrityViolationException.class);

        List<String> contractColumns = jdbc.queryForList(
                "select column_name from information_schema.columns where table_name = 'TRAVEL_CONTRACT'",
                String.class);
        assertThat(contractColumns).contains("BASE_PRICE").noneMatch(column -> column.contains("TOTAL"));
    }
}

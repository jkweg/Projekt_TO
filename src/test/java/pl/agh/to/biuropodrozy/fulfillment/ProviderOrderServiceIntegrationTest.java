package pl.agh.to.biuropodrozy.fulfillment;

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
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.contract.ContractDraft;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Zamówienia dla wykonawców: kto, co zamówił i kiedy, z podziałem na firmy zewnętrzne i pozostałych. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ProviderOrderServiceIntegrationTest {

    @Autowired
    private ProviderOrderService orders;

    @Autowired
    private ContractService contracts;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private CatalogService catalog;

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private Long agencyId;
    private Long annaId;
    private Long janId;
    private Long lotId;
    private Long otherAirlineId;
    private Long spaId;
    private Long hotelId;
    private Long lotFlightId;
    private Long otherFlightId;
    private Long fitnessId;
    private Long roomId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        agencyId = agencies.create("Słoneczne Podróże").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        janId = people.create("Jan", "Kowalski").getId();
        lotId = providers.create("LOT", ProviderType.AIRLINE).getId();
        otherAirlineId = providers.create("Wizz", ProviderType.AIRLINE).getId();
        spaId = providers.create("SPA Relax", ProviderType.SPA).getId();
        hotelId = providers.create("Hotel Morski", ProviderType.HOTEL_OR_SHIP).getId();
        lotFlightId = priced("Lot Gdańsk – Rodos", ServiceCategory.FLIGHT, lotId, "800");
        otherFlightId = priced("Wizz Gdańsk – Kreta", ServiceCategory.FLIGHT, otherAirlineId, "600");
        fitnessId = priced("Fitness", ServiceCategory.FITNESS, spaId, "50");
        roomId = priced("Pokój dwuosobowy", ServiceCategory.ACCOMMODATION, hotelId, "400");
    }

    private Long priced(String name, ServiceCategory category, Long providerId, String price) {
        Long id = catalog.createService(name, category, providerId).getId();
        catalog.setPrice(id, new BigDecimal(price));
        return id;
    }

    private void contract(String number, HolidayType type, LocalDate start, List<Long> companions, ItemLine... items) {
        contracts.create(new ContractDraft(number, agencyId, annaId, type, start, start.plusDays(7), "Rodos",
                new BigDecimal("3000"), companions, List.of(items)));
    }

    @Test
    void externalProviderSeesItsOrdersFromEveryHolidayType() {
        contract("U/1", HolidayType.ALL_INCLUSIVE, LocalDate.of(2027, 8, 1), List.of(janId),
                new ItemLine(lotFlightId, 2, ItemCharge.INCLUDED));
        contract("U/2", HolidayType.CRUISE, LocalDate.of(2027, 7, 1), List.of(),
                new ItemLine(lotFlightId, 1, ItemCharge.EXTRA));

        List<ProviderOrder> result = orders.ordersFor(lotId);

        assertThat(result).extracting(ProviderOrder::contractNumber, ProviderOrder::serviceName,
                        ProviderOrder::quantity, ProviderOrder::charge)
                .containsExactly(
                        tuple("U/2", "Lot Gdańsk – Rodos", 1, ItemCharge.EXTRA),
                        tuple("U/1", "Lot Gdańsk – Rodos", 2, ItemCharge.INCLUDED));
    }

    @Test
    void orderShowsWhoWhatAndWhen() {
        contract("U/1", HolidayType.ALL_INCLUSIVE, LocalDate.of(2027, 8, 1), List.of(janId),
                new ItemLine(lotFlightId, 2, ItemCharge.INCLUDED));

        ProviderOrder order = orders.ordersFor(lotId).get(0);

        assertThat(order.client().fullName()).isEqualTo("Anna Kowalska");
        assertThat(order.companions()).extracting(Person::fullName).containsExactly("Jan Kowalski");
        assertThat(order.travellers()).extracting(Person::fullName).containsExactly("Anna Kowalska", "Jan Kowalski");
        assertThat(order.participants()).isEqualTo(2);
        assertThat(order.period().startDate()).isEqualTo(LocalDate.of(2027, 8, 1));
        assertThat(order.period().endDate()).isEqualTo(LocalDate.of(2027, 8, 8));
    }

    @Test
    void providerDoesNotSeeOrdersOfOtherProviders() {
        contract("U/1", HolidayType.ALL_INCLUSIVE, LocalDate.of(2027, 8, 1), List.of(),
                new ItemLine(lotFlightId, 1, ItemCharge.INCLUDED));
        contract("U/2", HolidayType.CRUISE, LocalDate.of(2027, 8, 2), List.of(),
                new ItemLine(otherFlightId, 1, ItemCharge.EXTRA));

        assertThat(orders.ordersFor(lotId)).extracting(ProviderOrder::contractNumber).containsExactly("U/1");
        assertThat(orders.ordersFor(otherAirlineId)).extracting(ProviderOrder::contractNumber).containsExactly("U/2");
    }

    @Test
    void nonExternalProviderSeesOnlyDynamicPackageOrders() {
        contract("U/1", HolidayType.CRUISE, LocalDate.of(2027, 8, 1), List.of(),
                new ItemLine(fitnessId, 2, ItemCharge.EXTRA));
        contract("U/2", HolidayType.DYNAMIC_PACKAGE, LocalDate.of(2027, 8, 2), List.of(),
                new ItemLine(roomId, 1, ItemCharge.EXTRA));
        contract("U/3", HolidayType.ALL_INCLUSIVE, LocalDate.of(2027, 8, 3), List.of(),
                new ItemLine(roomId, 1, ItemCharge.INCLUDED));

        assertThat(orders.ordersFor(spaId)).isEmpty();
        assertThat(orders.ordersFor(hotelId)).extracting(ProviderOrder::contractNumber).containsExactly("U/2");
    }

    @Test
    void servicesWithoutProviderAreNotListedAnywhere() {
        Long legacyId = catalog.createService("Wycieczka stara").getId();
        catalog.setPrice(legacyId, BigDecimal.TEN);
        contract("U/1", HolidayType.CRUISE, LocalDate.of(2027, 8, 1), List.of(),
                new ItemLine(legacyId, 1, ItemCharge.EXTRA));

        assertThat(orders.ordersFor(lotId)).isEmpty();
        assertThat(orders.ordersFor(hotelId)).isEmpty();
    }

    @Test
    void unknownProviderIsReported() {
        assertThatThrownBy(() -> orders.ordersFor(999_999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void ordersFollowContractChanges() {
        contract("U/1", HolidayType.CRUISE, LocalDate.of(2027, 8, 1), List.of(), new ItemLine(fitnessId, 1, ItemCharge.EXTRA));
        contracts.orderExtra(contracts.findAll().get(0).getId(), lotFlightId, 1);

        assertThat(orders.ordersFor(lotId)).hasSize(1);
        Long itemId = contracts.findAll().get(0).getItems().stream()
                .filter(item -> item.getServiceName().startsWith("Lot")).findFirst().orElseThrow().getId();
        contracts.cancelExtra(contracts.findAll().get(0).getId(), itemId);

        assertThat(orders.ordersFor(lotId)).isEmpty();
    }
}

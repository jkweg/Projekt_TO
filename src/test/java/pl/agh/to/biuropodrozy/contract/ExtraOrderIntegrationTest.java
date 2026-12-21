package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.provider.ProviderType;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Zamawianie i wycofywanie usług dodatkowych w zawartej umowie. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ExtraOrderIntegrationTest {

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
    private Long fitnessId;
    private Long massageId;
    private Long poolId;
    private Long carId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        agencyId = agencies.create("Słoneczne Podróże").getId();
        annaId = people.create("Anna", "Kowalska").getId();
        Long spaId = providers.create("SPA Relax", ProviderType.SPA).getId();
        Long hotelId = providers.create("Hotel Morski", ProviderType.HOTEL_OR_SHIP).getId();
        Long rentId = providers.create("Rent Car", ProviderType.CAR_RENTAL).getId();
        fitnessId = catalog.createService("Fitness", ServiceCategory.FITNESS, spaId).getId();
        massageId = catalog.createService("Masaż", ServiceCategory.MASSAGE, spaId).getId();
        poolId = catalog.createService("Basen", ServiceCategory.POOL_BEACH, hotelId).getId();
        carId = catalog.createService("Wynajem auta", ServiceCategory.CAR_RENTAL, rentId).getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));
        catalog.setPrice(massageId, new BigDecimal("120"));
        catalog.setPrice(poolId, new BigDecimal("30"));
        catalog.setPrice(carId, new BigDecimal("300"));
    }

    private Long cruise(String wallet, ItemLine... items) {
        return contracts.create(new ContractDraft("M2/001", agencyId, annaId, HolidayType.CRUISE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Gdynia", new BigDecimal("2400"),
                new BigDecimal(wallet), List.of(), List.of(items))).getId();
    }

    @Test
    void orderedExtraIsAddedAtCurrentPriceAndCoveredByWallet() {
        Long id = cruise("1000");

        contracts.orderExtra(id, massageId, 2);

        TravelContract stored = contracts.get(id);
        assertThat(stored.getItems()).hasSize(1);
        assertThat(stored.getItems().get(0).getAgreedUnitPrice()).isEqualTo(new BigDecimal("120.00"));
        assertThat(stored.getItems().get(0).getCharge()).isEqualTo(ItemCharge.EXTRA);
        assertThat(stored.walletRemaining()).isEqualTo(new BigDecimal("760.00"));
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2400.00"));
    }

    @Test
    void amountAboveWalletRaisesTotal() {
        Long id = cruise("100");

        contracts.orderExtra(id, massageId, 2);

        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2540.00"));
    }

    @Test
    void secondOrderMergesIntoExistingLineAndKeepsAgreedPrice() {
        Long id = cruise("0", new ItemLine(fitnessId, 2, ItemCharge.EXTRA));
        catalog.setPrice(fitnessId, new BigDecimal("80"));

        contracts.orderExtra(id, fitnessId, 3);

        TravelContract stored = contracts.get(id);
        assertThat(stored.getItems()).hasSize(1);
        assertThat(stored.getItems().get(0).getQuantity()).isEqualTo(5);
        assertThat(stored.getItems().get(0).getAgreedUnitPrice()).isEqualTo(new BigDecimal("50.00"));
        assertThat(stored.totalAmount()).isEqualTo(new BigDecimal("2650.00"));
    }

    @Test
    void orderAgainstOfferIsRejectedAndNothingChanges() {
        Long id = cruise("0");

        assertThatThrownBy(() -> contracts.orderExtra(id, poolId, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zawsze w cenie");
        assertThatThrownBy(() -> contracts.orderExtra(id, carId, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nie jest dostępna");

        assertThat(contracts.get(id).getItems()).isEmpty();
    }

    @Test
    void invalidQuantityIsRejected() {
        Long id = cruise("0");

        assertThatThrownBy(() -> contracts.orderExtra(id, fitnessId, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ilość");
        assertThatThrownBy(() -> contracts.orderExtra(id, fitnessId, 10_000))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(contracts.get(id).getItems()).isEmpty();
    }

    @Test
    void serviceWithoutPriceCannotBeOrdered() {
        Long id = cruise("0");
        catalog.removePrice(fitnessId);

        assertThatThrownBy(() -> contracts.orderExtra(id, fitnessId, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nie ma ceny");
    }

    @Test
    void unknownContractOrServiceIsReported() {
        Long id = cruise("0");

        assertThatThrownBy(() -> contracts.orderExtra(999_999L, fitnessId, 1)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> contracts.orderExtra(id, 999_999L, 1)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void extraCanBeCancelled() {
        Long id = cruise("0", new ItemLine(fitnessId, 2, ItemCharge.EXTRA));
        Long itemId = contracts.get(id).getItems().get(0).getId();

        contracts.cancelExtra(id, itemId);

        assertThat(contracts.get(id).getItems()).isEmpty();
        assertThat(contracts.get(id).totalAmount()).isEqualTo(new BigDecimal("2400.00"));
    }

    @Test
    void includedItemCannotBeCancelledAsExtra() {
        Long id = cruise("0", new ItemLine(poolId, 1, ItemCharge.INCLUDED));
        Long itemId = contracts.get(id).getItems().get(0).getId();

        assertThatThrownBy(() -> contracts.cancelExtra(id, itemId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wliczona w cenę");
        assertThatThrownBy(() -> contracts.cancelExtra(id, 999_999L)).isInstanceOf(NotFoundException.class);

        assertThat(contracts.get(id).getItems()).hasSize(1);
    }

    @Test
    void lastServiceOfDynamicPackageCannotBeCancelled() {
        Long id = contracts.create(new ContractDraft("M2/002", agencyId, annaId, HolidayType.DYNAMIC_PACKAGE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Gdynia", new BigDecimal("500"),
                List.of(), List.of(new ItemLine(carId, 1, ItemCharge.EXTRA)))).getId();
        Long itemId = contracts.get(id).getItems().get(0).getId();

        assertThatThrownBy(() -> contracts.cancelExtra(id, itemId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("co najmniej jednej usługi");

        assertThat(contracts.get(id).getItems()).hasSize(1);
    }
}

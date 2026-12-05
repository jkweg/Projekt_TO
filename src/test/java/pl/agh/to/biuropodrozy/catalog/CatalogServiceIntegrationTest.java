package pl.agh.to.biuropodrozy.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Test bez transakcji testowej: każda operacja serwisu jest zatwierdzana,
 * a odczyt odbywa się w nowym kontekście, czyli rzeczywiście z bazy.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class CatalogServiceIntegrationTest {

    @Autowired
    private CatalogService catalog;

    @Autowired
    private TravelServiceRepository services;

    @Autowired
    private PriceListEntryRepository priceList;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @Test
    void addsServiceWithoutPriceAndThenPricesIt() {
        Long fitnessId = catalog.createService("Fitness").getId();

        assertThat(catalog.findAllServices()).extracting(TravelService::getName).containsExactly("Fitness");
        assertThat(catalog.findCurrentPrice(fitnessId)).isEmpty();

        catalog.setPrice(fitnessId, new BigDecimal("50"));

        PriceListEntry stored = catalog.findCurrentPrice(fitnessId).orElseThrow();
        assertThat(stored.getUnitPrice()).isEqualTo(new BigDecimal("50.00"));
        assertThat(stored.getService().getName()).isEqualTo("Fitness");
    }

    @Test
    void changingPriceUpdatesTheSingleEntryOfService() {
        Long fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));

        catalog.setPrice(fitnessId, new BigDecimal("80"));

        assertThat(priceList.count()).isEqualTo(1);
        assertThat(catalog.findCurrentPrice(fitnessId).orElseThrow().getUnitPrice())
                .isEqualTo(new BigDecimal("80.00"));
    }

    @Test
    void negativePriceIsRejectedAndPreviousPriceStays() {
        Long fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));

        assertThatThrownBy(() -> catalog.setPrice(fitnessId, new BigDecimal("-10")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(catalog.findCurrentPrice(fitnessId).orElseThrow().getUnitPrice())
                .isEqualTo(new BigDecimal("50.00"));
    }

    @Test
    void negativePriceForNewEntryCreatesNothing() {
        Long tripId = catalog.createService("Wycieczka").getId();

        assertThatThrownBy(() -> catalog.setPrice(tripId, new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(priceList.count()).isZero();
    }

    @Test
    void removingPriceKeepsServiceInCatalog() {
        Long fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));

        catalog.removePrice(fitnessId);

        assertThat(catalog.findCurrentPrice(fitnessId)).isEmpty();
        assertThat(catalog.getService(fitnessId).getName()).isEqualTo("Fitness");
        assertThat(catalog.findPriceList()).isEmpty();
    }

    @Test
    void listsPriceListSortedByServiceName() {
        Long nightId = catalog.createService("Nocleg").getId();
        Long fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(nightId, new BigDecimal("300"));
        catalog.setPrice(fitnessId, new BigDecimal("50"));

        assertThat(catalog.findPriceList())
                .extracting(entry -> entry.getService().getName(), PriceListEntry::getUnitPrice)
                .containsExactly(
                        tuple("Fitness", new BigDecimal("50.00")),
                        tuple("Nocleg", new BigDecimal("300.00")));
    }

    @Test
    void rejectsDuplicateServiceNameIgnoringCaseAndSpaces() {
        Long fitnessId = catalog.createService("Fitness").getId();
        Long tripId = catalog.createService("Wycieczka").getId();

        assertThatThrownBy(() -> catalog.createService("  fitness "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("już istnieje");
        assertThatThrownBy(() -> catalog.renameService(tripId, "FITNESS"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(catalog.getService(tripId).getName()).isEqualTo("Wycieczka");
        // Zmiana wielkości liter tej samej usługi nie jest duplikatem.
        assertThat(catalog.renameService(fitnessId, "FITNESS").getName()).isEqualTo("FITNESS");
    }

    @Test
    void deletingServiceAlsoDeletesItsPrice() {
        Long fitnessId = catalog.createService("Fitness").getId();
        catalog.setPrice(fitnessId, new BigDecimal("50"));

        catalog.deleteService(fitnessId);

        assertThat(services.existsById(fitnessId)).isFalse();
        assertThat(priceList.count()).isZero();
    }

    @Test
    void reportsMissingServiceOrPrice() {
        Long fitnessId = catalog.createService("Fitness").getId();

        assertThatThrownBy(() -> catalog.setPrice(999_999L, BigDecimal.TEN))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> catalog.removePrice(fitnessId))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> catalog.deleteService(999_999L))
                .isInstanceOf(NotFoundException.class);
    }
}

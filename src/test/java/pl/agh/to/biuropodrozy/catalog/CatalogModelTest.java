package pl.agh.to.biuropodrozy.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Testy jednostkowe usługi i pozycji cennika, bez Springa i bazy.
 */
class CatalogModelTest {

    @Test
    void serviceNameIsStrippedAndRequired() {
        assertThat(new TravelService("  Fitness ").getName()).isEqualTo("Fitness");
        assertThatThrownBy(() -> new TravelService(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nazwa usługi");
    }

    @Test
    void priceEntryStoresPriceInPlnWithGrosze() {
        PriceListEntry entry = new PriceListEntry(new TravelService("Fitness"), new BigDecimal("50"));

        assertThat(entry.getUnitPrice()).isEqualTo(new BigDecimal("50.00"));
        assertThat(entry.getService().getName()).isEqualTo("Fitness");
    }

    @Test
    void priceEntryRejectsNegativePrice() {
        TravelService fitness = new TravelService("Fitness");

        assertThatThrownBy(() -> new PriceListEntry(fitness, new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ujemne");
    }

    @Test
    void priceEntryRequiresService() {
        assertThatThrownBy(() -> new PriceListEntry(null, BigDecimal.TEN))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void invalidPriceChangeKeepsPreviousPrice() {
        PriceListEntry entry = new PriceListEntry(new TravelService("Fitness"), new BigDecimal("50"));

        assertThatThrownBy(() -> entry.changePrice(new BigDecimal("-80")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(entry.getUnitPrice()).isEqualTo(new BigDecimal("50.00"));

        entry.changePrice(new BigDecimal("80"));
        assertThat(entry.getUnitPrice()).isEqualTo(new BigDecimal("80.00"));
    }
}

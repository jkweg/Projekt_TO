package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TravelPeriodAndHolidayTypeTest {

    private static final LocalDate JULY_10 = LocalDate.of(2027, 7, 10);
    private static final LocalDate JULY_17 = LocalDate.of(2027, 7, 17);

    @Test
    void periodCountsDaysInclusive() {
        assertThat(new TravelPeriod(JULY_10, JULY_17).days()).isEqualTo(8);
    }

    @Test
    void oneDayTripHasEqualDates() {
        assertThat(new TravelPeriod(JULY_10, JULY_10).days()).isEqualTo(1);
    }

    @Test
    void endBeforeStartIsRejected() {
        assertThatThrownBy(() -> new TravelPeriod(JULY_17, JULY_10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nie może być wcześniejsza");
    }

    @Test
    void bothDatesAreRequired() {
        assertThatThrownBy(() -> new TravelPeriod(null, JULY_10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Data rozpoczęcia");
        assertThatThrownBy(() -> new TravelPeriod(JULY_10, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Data zakończenia");
    }

    @Test
    void holidayTypesHavePolishNamesAndCruisePlaceIsPort() {
        assertThat(HolidayType.ALL_INCLUSIVE.displayName()).isEqualTo("All Inclusive");
        assertThat(HolidayType.CRUISE.displayName()).isEqualTo("Wycieczkowiec");
        assertThat(HolidayType.DYNAMIC_PACKAGE.displayName()).isEqualTo("Dynamiczne pakietowanie");

        assertThat(HolidayType.CRUISE.placeLabel()).isEqualTo("Port rozpoczęcia rejsu");
        assertThat(HolidayType.ALL_INCLUSIVE.placeLabel()).isEqualTo("Miejsce wypoczynku");
    }
}

package pl.agh.to.biuropodrozy.agency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TravelAgencyTest {

    @Test
    void createsAgencyWithStrippedName() {
        TravelAgency agency = new TravelAgency("  Słoneczne Podróże  ");

        assertThat(agency.getName()).isEqualTo("Słoneczne Podróże");
    }

    @Test
    void rejectsBlankName() {
        assertThatThrownBy(() -> new TravelAgency("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nazwa biura");
    }

    @Test
    void renameKeepsPreviousNameWhenNewOneIsInvalid() {
        TravelAgency agency = new TravelAgency("Biuro A");

        assertThatThrownBy(() -> agency.rename(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(agency.getName()).isEqualTo("Biuro A");

        agency.rename("Biuro B");
        assertThat(agency.getName()).isEqualTo("Biuro B");
    }
}

package pl.agh.to.biuropodrozy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyRulesTest {

    @Test
    void normalizesAmountToTwoDecimalPlaces() {
        assertThat(MoneyRules.requireNonNegativeAmount(new BigDecimal("50"), "Cena"))
                .isEqualTo(new BigDecimal("50.00"));
        assertThat(MoneyRules.requireNonNegativeAmount(new BigDecimal("12.5"), "Cena"))
                .isEqualTo(new BigDecimal("12.50"));
        assertThat(MoneyRules.requireNonNegativeAmount(new BigDecimal("12.300"), "Cena"))
                .isEqualTo(new BigDecimal("12.30"));
    }

    @Test
    void acceptsZeroForServicesIncludedInPrice() {
        assertThat(MoneyRules.requireNonNegativeAmount(BigDecimal.ZERO, "Cena"))
                .isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void rejectsNegativeAmount() {
        assertThatThrownBy(() -> MoneyRules.requireNonNegativeAmount(new BigDecimal("-0.01"), "Cena"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Pole „Cena” nie może być ujemne.");
    }

    @Test
    void rejectsMissingAmount() {
        assertThatThrownBy(() -> MoneyRules.requireNonNegativeAmount(null, "Cena"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Pole „Cena” jest wymagane.");
    }

    @Test
    void rejectsFractionsOfGrosz() {
        assertThatThrownBy(() -> MoneyRules.requireNonNegativeAmount(new BigDecimal("10.005"), "Cena"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2 miejsca po przecinku");
    }

    @Test
    void rejectsAmountExceedingDatabaseColumn() {
        assertThat(MoneyRules.requireNonNegativeAmount(new BigDecimal("9999999999.99"), "Cena"))
                .isEqualTo(new BigDecimal("9999999999.99"));
        assertThatThrownBy(() -> MoneyRules.requireNonNegativeAmount(new BigDecimal("10000000000"), "Cena"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("przekracza");
    }
}

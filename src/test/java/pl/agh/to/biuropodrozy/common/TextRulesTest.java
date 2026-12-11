package pl.agh.to.biuropodrozy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TextRulesTest {

    @Test
    void stripsSurroundingWhitespace() {
        assertThat(TextRules.requireText("  Gdynia  ", "Miejsce", 50)).isEqualTo("Gdynia");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t\n"})
    void rejectsValueWithoutContent(String value) {
        assertThatThrownBy(() -> TextRules.requireText(value, "Miejsce", 50))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Pole „Miejsce” jest wymagane.");
    }

    @Test
    void rejectsValueLongerThanLimitAfterStripping() {
        assertThat(TextRules.requireText("  abc  ", "Kod", 3)).isEqualTo("abc");
        assertThatThrownBy(() -> TextRules.requireText("abcd", "Kod", 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("najwyżej 3 znaków");
    }
}

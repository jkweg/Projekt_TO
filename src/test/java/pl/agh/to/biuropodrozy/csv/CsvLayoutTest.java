package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.csv.CsvLayout.Column;
import pl.agh.to.biuropodrozy.csv.CsvLayout.RecordType;

class CsvLayoutTest {

    @Test
    void headerStartsWithRecordTypeAndHasUniqueColumnNames() {
        assertThat(CsvLayout.HEADER[0]).isEqualTo("record_type");
        assertThat(Arrays.stream(CsvLayout.HEADER).distinct().count()).isEqualTo(CsvLayout.HEADER.length);
    }

    @Test
    void recordTypesAreOrderedSoThatReferencedRecordsComeFirst() {
        assertThat(RecordType.values()).containsExactly(RecordType.AGENCY, RecordType.PERSON, RecordType.SERVICE,
                RecordType.PRICE, RecordType.CONTRACT, RecordType.COMPANION, RecordType.ITEM);
    }

    @Test
    void currentAndAgreedPricesUseSeparateColumns() {
        assertThat(RecordType.PRICE.columns()).contains(Column.UNIT_PRICE).doesNotContain(Column.AGREED_UNIT_PRICE);
        assertThat(RecordType.ITEM.columns()).contains(Column.AGREED_UNIT_PRICE).doesNotContain(Column.UNIT_PRICE);
    }

    @Test
    void rowFormatsValuesAndLeavesUnusedColumnsEmpty() {
        var values = CsvLayout.row(RecordType.CONTRACT)
                .set(Column.ID, 7L)
                .set(Column.HOLIDAY_TYPE, HolidayType.CRUISE)
                .set(Column.START_DATE, LocalDate.of(2027, 7, 10))
                .set(Column.BASE_PRICE, new BigDecimal("2400.00"))
                .set(Column.PLACE, null)
                .values();

        assertThat(values).hasSize(CsvLayout.HEADER.length);
        assertThat(values.get(Column.RECORD_TYPE.ordinal())).isEqualTo("CONTRACT");
        assertThat(values.get(Column.ID.ordinal())).isEqualTo("7");
        assertThat(values.get(Column.HOLIDAY_TYPE.ordinal())).isEqualTo("CRUISE");
        assertThat(values.get(Column.START_DATE.ordinal())).isEqualTo("2027-07-10");
        assertThat(values.get(Column.BASE_PRICE.ordinal())).isEqualTo("2400.00");
        assertThat(values.get(Column.PLACE.ordinal())).isEmpty();
        assertThat(values.get(Column.NAME.ordinal())).isEmpty();
    }

    @Test
    void amountsAreWrittenWithoutExponentNotation() {
        var values = CsvLayout.row(RecordType.PRICE).set(Column.UNIT_PRICE, new BigDecimal("1E+3")).values();

        assertThat(values.get(Column.UNIT_PRICE.ordinal())).isEqualTo("1000");
    }
}

package pl.agh.to.biuropodrozy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pl.agh.to.biuropodrozy.DatabaseCleaner;

/**
 * Biuro i usługa dzielą pola identyfikatora i nazwy, ale każda tabela ma własne ograniczenia
 * kolumny {@code name}: biuro do 200 znaków, usługa do 150 znaków i bez powtórzeń.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class NamedEntitySchemaIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    private Map<String, Object> nameColumn(String table) {
        return jdbc.queryForMap("select character_maximum_length as max_length, is_nullable as nullable"
                + " from information_schema.columns where table_name = ? and column_name = 'NAME'", table);
    }

    @Test
    void agencyNameIsRequiredUpTo200CharactersAndMayRepeat() {
        Map<String, Object> column = nameColumn("TRAVEL_AGENCY");
        assertThat(((Number) column.get("max_length")).intValue()).isEqualTo(200);
        assertThat(column.get("nullable")).isEqualTo("NO");

        jdbc.update("insert into travel_agency (name) values ('Biuro Pod Żaglami')");
        jdbc.update("insert into travel_agency (name) values ('Biuro Pod Żaglami')");
        assertThat(jdbc.queryForObject("select count(*) from travel_agency", Integer.class)).isEqualTo(2);
    }

    @Test
    void serviceNameIsRequiredUpTo150CharactersAndUnique() {
        Map<String, Object> column = nameColumn("TRAVEL_SERVICE");
        assertThat(((Number) column.get("max_length")).intValue()).isEqualTo(150);
        assertThat(column.get("nullable")).isEqualTo("NO");

        jdbc.update("insert into travel_service (name) values ('Fitness')");
        assertThatThrownBy(() -> jdbc.update("insert into travel_service (name) values ('Fitness')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

package pl.agh.to.biuropodrozy;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Czyści testową bazę przed każdym testem integracyjnym w kolejności zgodnej z kluczami obcymi
 * (najpierw umowy i ich powiązania, na końcu biura). Dołączany przez {@code @Import(DatabaseCleaner.class)}.
 */
@TestComponent
public class DatabaseCleaner {

    private final JdbcTemplate jdbc;

    public DatabaseCleaner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void clean() {
        jdbc.update("delete from contract_payment");
        jdbc.update("delete from contract_item");
        jdbc.update("delete from contract_companion");
        jdbc.update("delete from travel_contract");
        jdbc.update("delete from price_list_entry");
        jdbc.update("delete from travel_service");
        jdbc.update("delete from service_provider");
        jdbc.update("delete from person");
        jdbc.update("delete from travel_agency");
    }
}

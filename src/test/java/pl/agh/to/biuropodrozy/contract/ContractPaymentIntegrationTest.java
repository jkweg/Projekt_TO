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
import org.springframework.jdbc.core.JdbcTemplate;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.person.PersonService;

/** Wpłaty zapisane w bazie i ich wpływ na usuwanie umów. */
@SpringBootTest
@Import(DatabaseCleaner.class)
class ContractPaymentIntegrationTest {

    private static final LocalDate JUNE_1 = LocalDate.of(2027, 6, 1);
    private static final LocalDate JUNE_15 = LocalDate.of(2027, 6, 15);

    @Autowired
    private ContractService contracts;

    @Autowired
    private TravelAgencyService agencies;

    @Autowired
    private PersonService people;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    private Long contractId;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        Long agencyId = agencies.create("Słoneczne Podróże").getId();
        Long annaId = people.create("Anna", "Kowalska").getId();
        contractId = contracts.create(new ContractDraft("M2/001", agencyId, annaId, HolidayType.ALL_INCLUSIVE,
                LocalDate.of(2027, 7, 10), LocalDate.of(2027, 7, 17), "Rodos", new BigDecimal("3000"),
                List.of(), List.of())).getId();
    }

    @Test
    void paymentsAreStoredAndSortedByDate() {
        contracts.recordPayment(contractId, new BigDecimal("500"), JUNE_15, "Rata");
        contracts.recordPayment(contractId, new BigDecimal("1000"), JUNE_1, "Zaliczka");

        TravelContract stored = contracts.get(contractId);

        assertThat(stored.getPayments()).extracting(Payment::getDescription).containsExactly("Zaliczka", "Rata");
        assertThat(stored.totalPaid()).isEqualTo(new BigDecimal("1500.00"));
        assertThat(stored.balance()).isEqualTo(new BigDecimal("1500.00"));
        assertThat(stored.paymentStatus()).isEqualTo(PaymentStatus.PARTIAL);
    }

    @Test
    void invalidPaymentIsNotStored() {
        assertThatThrownBy(() -> contracts.recordPayment(contractId, BigDecimal.ZERO, JUNE_1, null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(contracts.get(contractId).getPayments()).isEmpty();
    }

    @Test
    void paymentCanBeRemoved() {
        contracts.recordPayment(contractId, new BigDecimal("500"), JUNE_1, null);
        Long paymentId = contracts.get(contractId).getPayments().get(0).getId();

        contracts.removePayment(contractId, paymentId);

        assertThat(contracts.get(contractId).getPayments()).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from contract_payment", Integer.class)).isZero();
    }

    @Test
    void unknownPaymentOrContractIsReported() {
        assertThatThrownBy(() -> contracts.removePayment(contractId, 999_999L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> contracts.recordPayment(999_999L, BigDecimal.TEN, JUNE_1, null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void contractWithPaymentsCannotBeDeleted() {
        contracts.recordPayment(contractId, new BigDecimal("500"), JUNE_1, null);

        assertThatThrownBy(() -> contracts.delete(contractId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zaksięgowane wpłaty");

        assertThat(contracts.findAll()).hasSize(1);
    }

    @Test
    void contractCanBeDeletedAfterPaymentsAreRemoved() {
        contracts.recordPayment(contractId, new BigDecimal("500"), JUNE_1, null);
        contracts.removePayment(contractId, contracts.get(contractId).getPayments().get(0).getId());

        contracts.delete(contractId);

        assertThat(contracts.findAll()).isEmpty();
    }

    @Test
    void editingContractKeepsPayments() {
        contracts.recordPayment(contractId, new BigDecimal("500"), JUNE_1, null);
        TravelContract before = contracts.get(contractId);

        contracts.update(contractId, new ContractDraft("M2/001", before.getAgency().getId(),
                before.getClient().getId(), HolidayType.ALL_INCLUSIVE, LocalDate.of(2027, 7, 10),
                LocalDate.of(2027, 7, 17), "Kreta", new BigDecimal("3200"), List.of(), List.of()));

        TravelContract stored = contracts.get(contractId);
        assertThat(stored.getPayments()).hasSize(1);
        assertThat(stored.balance()).isEqualTo(new BigDecimal("2700.00"));
    }
}

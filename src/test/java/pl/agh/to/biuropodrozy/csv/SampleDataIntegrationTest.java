package pl.agh.to.biuropodrozy.csv;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pl.agh.to.biuropodrozy.DatabaseCleaner;
import pl.agh.to.biuropodrozy.accounting.AccountingService;
import pl.agh.to.biuropodrozy.accounting.AccountingTotals;
import pl.agh.to.biuropodrozy.contract.ContractService;
import pl.agh.to.biuropodrozy.contract.PaymentStatus;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.fulfillment.ProviderOrder;
import pl.agh.to.biuropodrozy.fulfillment.ProviderOrderService;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/**
 * Plik {@code docs/przyklad-m2.csv} jest poprawnym zestawem do pokazu: obejmuje trzy formy wypoczynku,
 * wykonawców, portfel pasażera i wpłaty. Test pilnuje, aby plik nie rozjechał się z regułami aplikacji.
 */
@SpringBootTest
@Import(DatabaseCleaner.class)
class SampleDataIntegrationTest {

    private static final Path SAMPLE = Path.of("docs", "przyklad-m2.csv");

    @Autowired
    private CsvImportService importer;

    @Autowired
    private ContractService contracts;

    @Autowired
    private AccountingService accounting;

    @Autowired
    private ServiceProviderService providers;

    @Autowired
    private ProviderOrderService orders;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
    }

    private ImportSummary importSample() throws IOException {
        return importer.replaceAllData(Files.readString(SAMPLE, StandardCharsets.UTF_8));
    }

    private Map<String, TravelContract> contractsByNumber() {
        return contracts.findAll().stream().collect(Collectors.toMap(TravelContract::getNumber, Function.identity()));
    }

    private Long providerId(String name) {
        return providers.findAll().stream().filter(provider -> provider.getName().equals(name))
                .map(ServiceProvider::getId).findFirst().orElseThrow();
    }

    @Test
    void sampleFileIsImportedWithoutErrors() throws IOException {
        ImportSummary summary = importSample();

        assertThat(summary).isEqualTo(new ImportSummary(2, 6, 14, 14, 4, 3, 27, 8, 5));
    }

    @Test
    void sampleContractsHaveExpectedAmountsAndPaymentStatuses() throws IOException {
        importSample();

        Map<String, TravelContract> byNumber = contractsByNumber();
        assertThat(byNumber.get("M2/001").totalAmount()).isEqualByComparingTo("6800");
        assertThat(byNumber.get("M2/001").paymentStatus()).isEqualTo(PaymentStatus.PAID);
        TravelContract cruise = byNumber.get("M2/002");
        assertThat(cruise.getPassengerWallet()).isEqualByComparingTo("1000");
        assertThat(cruise.walletUsed()).isEqualByComparingTo("1000");
        assertThat(cruise.surcharge()).isEqualByComparingTo("120");
        assertThat(cruise.totalAmount()).isEqualByComparingTo("4920");
        assertThat(cruise.paymentStatus()).isEqualTo(PaymentStatus.PARTIAL);
        assertThat(byNumber.get("M2/003").totalAmount()).isEqualByComparingTo("6910");
        assertThat(byNumber.get("M2/004").totalAmount()).isEqualByComparingTo("850");
        assertThat(byNumber.get("M2/004").paymentStatus()).isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    void sampleAccountingTotalsAddUp() throws IOException {
        importSample();

        AccountingTotals totals = accounting.totals(accounting.statements(null));

        assertThat(totals.contractCount()).isEqualTo(4);
        assertThat(totals.due()).isEqualByComparingTo(new BigDecimal("19480"));
        assertThat(totals.paid()).isEqualByComparingTo(new BigDecimal("11800"));
        assertThat(totals.outstanding()).isEqualByComparingTo(new BigDecimal("7680"));
        assertThat(totals.overpaid()).isEqualByComparingTo("0");
    }

    @Test
    void sampleProviderListsShowOnlyOrdersThatConcernThem() throws IOException {
        importSample();

        List<ProviderOrder> airline = orders.ordersFor(providerId("Polskie Linie Lotnicze LOT"));
        List<ProviderOrder> tours = orders.ordersFor(providerId("Egipt Tours"));
        List<ProviderOrder> hotel = orders.ordersFor(providerId("Hotel Aqua Resort"));

        assertThat(airline).extracting(ProviderOrder::contractNumber).containsExactly("M2/001", "M2/003");
        assertThat(tours).extracting(ProviderOrder::contractNumber).containsExactly("M2/001", "M2/002", "M2/003");
        assertThat(hotel).extracting(ProviderOrder::contractNumber).containsExactly("M2/003");
    }
}

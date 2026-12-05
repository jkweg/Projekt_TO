package pl.agh.to.biuropodrozy.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import pl.agh.to.biuropodrozy.DatabaseCleaner;

@SpringBootTest
@Import(DatabaseCleaner.class)
class CatalogControllerTest {

    private static final String NBSP = " ";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private CatalogService catalog;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        databaseCleaner.clean();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void createdServiceIsListedOutsideThePriceList() throws Exception {
        mvc.perform(post("/services").param("name", "Wycieczka do Gdańska"))
                .andExpect(redirectedUrl("/services"));

        mvc.perform(get("/services"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Wycieczka do Gdańska")))
                .andExpect(content().string(containsString("poza cennikiem")));
    }

    @Test
    void duplicateServiceNameShowsFormAgain() throws Exception {
        catalog.createService("Fitness");

        mvc.perform(post("/services").param("name", "fitness"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Usługa o nazwie „fitness” już istnieje.")));

        assertThat(catalog.findAllServices()).hasSize(1);
    }

    @Test
    void priceIsSavedAndShownInPolishFormat() throws Exception {
        Long id = catalog.createService("Nocleg").getId();

        mvc.perform(post("/services/{id}/price", id).param("unitPrice", "1250.5"))
                .andExpect(redirectedUrl("/services"))
                .andExpect(flash().attribute("successMessage", containsString("1" + NBSP + "250,50" + NBSP + "zł.")));

        assertThat(catalog.findCurrentPrice(id)).get().extracting(PriceListEntry::getUnitPrice)
                .isEqualTo(new BigDecimal("1250.50"));
        mvc.perform(get("/services"))
                .andExpect(content().string(containsString("1" + NBSP + "250,50" + NBSP + "zł")));
    }

    @Test
    void priceThatIsNotANumberIsRejectedWithReadableMessage() throws Exception {
        Long id = catalog.createService("Nocleg").getId();

        mvc.perform(post("/services/{id}/price", id).param("unitPrice", "dużo"))
                .andExpect(redirectedUrl("/services"))
                .andExpect(flash().attribute("errorMessage",
                        "Cena usługi „Nocleg”: Podaj kwotę liczbą, np. 2500 lub 2500.50."));

        assertThat(catalog.findCurrentPrice(id)).isEmpty();
    }

    @Test
    void negativePriceIsRejectedAndPreviousPriceStays() throws Exception {
        Long id = catalog.createService("Nocleg").getId();
        catalog.setPrice(id, new BigDecimal("100"));

        mvc.perform(post("/services/{id}/price", id).param("unitPrice", "-5"))
                .andExpect(flash().attribute("errorMessage",
                        "Cena usługi „Nocleg”: Pole „Cena jednostkowa” nie może być ujemne."));

        assertThat(catalog.findCurrentPrice(id)).get().extracting(PriceListEntry::getUnitPrice)
                .isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void priceCanBeRemovedFromPriceList() throws Exception {
        Long id = catalog.createService("Nocleg").getId();
        catalog.setPrice(id, new BigDecimal("100"));

        mvc.perform(post("/services/{id}/price/delete", id))
                .andExpect(redirectedUrl("/services"));

        assertThat(catalog.findCurrentPrice(id)).isEmpty();
        assertThat(catalog.findAllServices()).hasSize(1);
    }
}

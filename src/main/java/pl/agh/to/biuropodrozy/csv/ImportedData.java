package pl.agh.to.biuropodrozy.csv;

import java.util.List;
import pl.agh.to.biuropodrozy.agency.TravelAgency;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.person.Person;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;

/**
 * Dane odczytane z poprawnego pliku: nowe, jeszcze niezapisane obiekty z odtworzonymi powiązaniami.
 * Umowy zawierają już swoich uczestników i pozycje.
 */
public record ImportedData(List<TravelAgency> agencies, List<Person> people, List<ServiceProvider> providers,
                           List<TravelService> services, List<PriceListEntry> prices,
                           List<TravelContract> contracts) {

    public ImportedData {
        agencies = List.copyOf(agencies);
        people = List.copyOf(people);
        providers = List.copyOf(providers);
        services = List.copyOf(services);
        prices = List.copyOf(prices);
        contracts = List.copyOf(contracts);
    }

    public ImportSummary summary() {
        int companions = contracts.stream().mapToInt(contract -> contract.getCompanions().size()).sum();
        int items = contracts.stream().mapToInt(contract -> contract.getItems().size()).sum();
        int payments = contracts.stream().mapToInt(contract -> contract.getPayments().size()).sum();
        return new ImportSummary(agencies.size(), people.size(), services.size(), prices.size(),
                contracts.size(), companions, items, providers.size(), payments);
    }
}

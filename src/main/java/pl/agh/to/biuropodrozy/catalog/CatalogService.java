package pl.agh.to.biuropodrozy.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;
import pl.agh.to.biuropodrozy.provider.ServiceProviderRepository;

/**
 * Operacje na katalogu usług i cenniku.
 */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final TravelServiceRepository services;
    private final PriceListEntryRepository priceList;
    private final ServiceProviderRepository providers;

    public CatalogService(TravelServiceRepository services, PriceListEntryRepository priceList,
                          ServiceProviderRepository providers) {
        this.services = services;
        this.priceList = priceList;
        this.providers = providers;
    }

    // --- Usługi ---

    public List<TravelService> findAllServices() {
        return services.findAllByOrderByNameAscIdAsc();
    }

    public TravelService getService(Long id) {
        return services.findById(id)
                .orElseThrow(() -> new NotFoundException("Usługa", id));
    }

    @Transactional
    public TravelService createService(String name) {
        TravelService service = new TravelService(name);
        if (services.existsByNameIgnoreCase(service.getName())) {
            throw duplicateName(service.getName());
        }
        return services.save(service);
    }

    /**
     * Tworzy usługę z kategorią i wykonawcą (m2). Kategoria i wykonawca podawane są razem;
     * wykonawca musi być rodzaju przewidzianego dla kategorii.
     */
    @Transactional
    public TravelService createService(String name, ServiceCategory category, Long providerId) {
        TravelService service = new TravelService(name);
        if (services.existsByNameIgnoreCase(service.getName())) {
            throw duplicateName(service.getName());
        }
        service.classify(category, findProvider(providerId));
        return services.save(service);
    }

    /**
     * Ustala kategorię i wykonawcę istniejącej usługi albo ({@code category == null}) zdejmuje klasyfikację.
     * Usługi zamówionej w umowach nie można przenieść do innej kategorii, bo zmieniłoby to zasady,
     * według których te umowy zostały zawarte; można za to zmienić wykonawcę w tej samej kategorii.
     */
    @Transactional
    public TravelService classifyService(Long id, ServiceCategory category, Long providerId) {
        TravelService service = getService(id);
        if (service.getCategory() != category) {
            List<String> contractNumbers = services.findNumbersOfContractsWithService(id);
            if (!contractNumbers.isEmpty()) {
                throw new IllegalArgumentException("Nie można zmienić kategorii usługi „" + service.getName()
                        + "”: jest zamówiona w umowach " + String.join(", ", contractNumbers) + ".");
            }
        }
        service.classify(category, findProvider(providerId));
        return service;
    }

    private ServiceProvider findProvider(Long providerId) {
        if (providerId == null) {
            return null;
        }
        return providers.findById(providerId)
                .orElseThrow(() -> new NotFoundException("Wykonawca", providerId));
    }

    @Transactional
    public TravelService renameService(Long id, String newName) {
        TravelService service = getService(id);
        // Walidacja na kopii, aby przy duplikacie nie zmieniać zarządzanej encji.
        String validName = new TravelService(newName).getName();
        if (services.existsByNameIgnoreCaseAndIdNot(validName, id)) {
            throw duplicateName(validName);
        }
        service.rename(validName);
        return service;
    }

    /**
     * Usuwa usługę razem z jej pozycją cennika, bo cena bez usługi nie ma znaczenia.
     * Usługi zamówionej w umowie nie można usunąć: pozycja umowy wskazuje usługę z katalogu.
     */
    @Transactional
    public void deleteService(Long id) {
        TravelService service = getService(id);
        List<String> contractNumbers = services.findNumbersOfContractsWithService(id);
        if (!contractNumbers.isEmpty()) {
            throw new EntityInUseException("usługa „" + service.getName() + "”", contractNumbers);
        }
        priceList.findByServiceId(id).ifPresent(priceList::delete);
        services.delete(service);
    }

    // --- Cennik ---

    public List<PriceListEntry> findPriceList() {
        return priceList.findAllByOrderByServiceNameAscIdAsc();
    }

    public Optional<PriceListEntry> findCurrentPrice(Long serviceId) {
        return priceList.findByServiceId(serviceId);
    }

    /**
     * Ustala bieżącą cenę usługi: tworzy pozycję cennika albo zmienia istniejącą.
     * Nie wpływa na ceny zapisane wcześniej w pozycjach umów.
     */
    @Transactional
    public PriceListEntry setPrice(Long serviceId, BigDecimal unitPrice) {
        Optional<PriceListEntry> existing = priceList.findByServiceId(serviceId);
        if (existing.isPresent()) {
            existing.get().changePrice(unitPrice);
            return existing.get();
        }
        return priceList.save(new PriceListEntry(getService(serviceId), unitPrice));
    }

    /**
     * Usuwa usługę z cennika. Usługa zostaje w katalogu, ale nie można jej dodać do nowej umowy,
     * dopóki nie dostanie ceny.
     */
    @Transactional
    public void removePrice(Long serviceId) {
        PriceListEntry entry = priceList.findByServiceId(serviceId)
                .orElseThrow(() -> new NotFoundException("Pozycja cennika dla usługi", serviceId));
        priceList.delete(entry);
    }

    private static IllegalArgumentException duplicateName(String name) {
        return new IllegalArgumentException("Usługa o nazwie „" + name + "” już istnieje.");
    }
}

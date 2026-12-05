package pl.agh.to.biuropodrozy.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Operacje na katalogu usług i cenniku.
 */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final TravelServiceRepository services;
    private final PriceListEntryRepository priceList;

    public CatalogService(TravelServiceRepository services, PriceListEntryRepository priceList) {
        this.services = services;
        this.priceList = priceList;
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

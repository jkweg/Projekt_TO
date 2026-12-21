package pl.agh.to.biuropodrozy.provider;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Operacje na wykonawcach usług. Nazwa wykonawcy jest unikalna bez względu na wielkość liter.
 */
@Service
@Transactional(readOnly = true)
public class ServiceProviderService {

    private final ServiceProviderRepository providers;

    public ServiceProviderService(ServiceProviderRepository providers) {
        this.providers = providers;
    }

    public List<ServiceProvider> findAll() {
        return providers.findAllByOrderByNameAscIdAsc();
    }

    public ServiceProvider get(Long id) {
        return providers.findById(id)
                .orElseThrow(() -> new NotFoundException("Wykonawca", id));
    }

    @Transactional
    public ServiceProvider create(String name, ProviderType type) {
        ServiceProvider provider = new ServiceProvider(name, type);
        if (providers.existsByNameIgnoreCase(provider.getName())) {
            throw duplicateName(provider.getName());
        }
        return providers.save(provider);
    }

    /**
     * Zmienia nazwę i rodzaj wykonawcy. Przy błędzie żadne z pól nie zostaje zmienione.
     * Rodzaju nie można zmienić, dopóki wykonawca realizuje usługi z katalogu: kategoria usługi
     * wymaga wykonawcy określonego rodzaju.
     */
    @Transactional
    public ServiceProvider update(Long id, String newName, ProviderType newType) {
        ServiceProvider provider = get(id);
        // Walidacja na kopii, aby przy błędzie nie zmieniać zarządzanej encji.
        ServiceProvider validated = new ServiceProvider(newName, newType);
        if (providers.existsByNameIgnoreCaseAndIdNot(validated.getName(), id)) {
            throw duplicateName(validated.getName());
        }
        if (provider.getType() != validated.getType()) {
            List<String> serviceNames = providers.findNamesOfServicesWithProvider(id);
            if (!serviceNames.isEmpty()) {
                throw new IllegalArgumentException("Nie można zmienić rodzaju wykonawcy „" + provider.getName()
                        + "”: realizuje usługi: " + String.join(", ", serviceNames)
                        + ". Najpierw przypisz tym usługom innego wykonawcę.");
            }
        }
        provider.rename(validated.getName());
        provider.changeType(validated.getType());
        return provider;
    }

    /** Usuwa wykonawcę, który nie realizuje żadnej usługi z katalogu. */
    @Transactional
    public void delete(Long id) {
        ServiceProvider provider = get(id);
        List<String> serviceNames = providers.findNamesOfServicesWithProvider(id);
        if (!serviceNames.isEmpty()) {
            throw EntityInUseException.usedByServices("wykonawca „" + provider.getName() + "”", serviceNames);
        }
        providers.delete(provider);
    }

    private static IllegalArgumentException duplicateName(String name) {
        return new IllegalArgumentException("Wykonawca o nazwie „" + name + "” już istnieje.");
    }
}

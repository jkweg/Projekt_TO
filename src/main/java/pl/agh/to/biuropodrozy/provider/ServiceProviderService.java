package pl.agh.to.biuropodrozy.provider;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

    /** Zmienia nazwę i rodzaj wykonawcy. Przy błędzie żadne z pól nie zostaje zmienione. */
    @Transactional
    public ServiceProvider update(Long id, String newName, ProviderType newType) {
        ServiceProvider provider = get(id);

        ServiceProvider validated = new ServiceProvider(newName, newType);
        if (providers.existsByNameIgnoreCaseAndIdNot(validated.getName(), id)) {
            throw duplicateName(validated.getName());
        }
        provider.rename(validated.getName());
        provider.changeType(validated.getType());
        return provider;
    }

    @Transactional
    public void delete(Long id) {
        providers.delete(get(id));
    }

    private static IllegalArgumentException duplicateName(String name) {
        return new IllegalArgumentException("Wykonawca o nazwie „" + name + "” już istnieje.");
    }
}

package pl.agh.to.biuropodrozy.fulfillment;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.contract.ContractItem;
import pl.agh.to.biuropodrozy.contract.ContractItemRepository;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.provider.ServiceProvider;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/**
 * Lista zamówień dla wykonawcy usług. Wykonawca widzi tylko zamówienia dotyczące jego usług:
 * <ul>
 *   <li>firmy zewnętrzne (linie lotnicze, ubezpieczyciel, wypożyczalnia aut, lokalne firmy wycieczkowe)
 *       dostają zamówienia ze wszystkich form wypoczynku;</li>
 *   <li>pozostali wykonawcy (hotel lub statek, restauracja, SPA, statek) realizują usługi w ramach oferty
 *       biura, więc zamówienia dostają dopiero w dynamicznym pakietowaniu, w którym wszystko
 *       realizują zewnętrzne firmy.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class ProviderOrderService {

    private final ServiceProviderService providers;
    private final ContractItemRepository items;

    public ProviderOrderService(ServiceProviderService providers, ContractItemRepository items) {
        this.providers = providers;
        this.items = items;
    }

    /** Zamówienia wykonawcy, od najwcześniejszego terminu wyjazdu. */
    public List<ProviderOrder> ordersFor(Long providerId) {
        ServiceProvider provider = providers.get(providerId);
        return items.findAllForProvider(providerId).stream()
                .filter(item -> provider.isExternal()
                        || item.getContract().getHolidayType() == HolidayType.DYNAMIC_PACKAGE)
                .map(ProviderOrderService::toOrder)
                .toList();
    }

    private static ProviderOrder toOrder(ContractItem item) {
        TravelContract contract = item.getContract();
        return new ProviderOrder(contract.getNumber(), contract.getClient(), contract.getCompanions(),
                item.getServiceName(), item.getQuantity(), item.getCharge(), contract.getPeriod(),
                contract.getHolidayType());
    }
}

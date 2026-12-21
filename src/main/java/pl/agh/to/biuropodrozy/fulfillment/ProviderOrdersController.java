package pl.agh.to.biuropodrozy.fulfillment;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;

/** Prosta lista zamówień dotyczących wykonawcy: kto, co zamówił i kiedy. */
@Controller
@RequestMapping("/providers/{id}/orders")
public class ProviderOrdersController {

    private final ProviderOrderService orders;
    private final ServiceProviderService providers;

    public ProviderOrdersController(ProviderOrderService orders, ServiceProviderService providers) {
        this.orders = orders;
        this.providers = providers;
    }

    @GetMapping
    public String list(@PathVariable Long id, Model model) {
        model.addAttribute("provider", providers.get(id));
        model.addAttribute("orders", orders.ordersFor(id));
        return "fulfillment/orders";
    }
}

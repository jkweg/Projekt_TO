package pl.agh.to.biuropodrozy.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.provider.ServiceProviderService;
import pl.agh.to.biuropodrozy.web.FlashMessages;
import pl.agh.to.biuropodrozy.web.ViewFormat;

/**
 * Katalog usług i cennik na jednej stronie: każda usługa ma swoją bieżącą cenę albo jest poza cennikiem.
 */
@Controller
@RequestMapping("/services")
public class CatalogController {

    private static final String VIEW = "services/list";

    private final CatalogService catalog;
    private final ServiceProviderService providers;
    private final MessageSource messages;
    private final ViewFormat format;

    public CatalogController(CatalogService catalog, ServiceProviderService providers,
                             MessageSource messages, ViewFormat format) {
        this.catalog = catalog;
        this.providers = providers;
        this.messages = messages;
        this.format = format;
    }

    /** Wiersz tabeli: usługa i jej bieżąca cena ({@code null}, gdy usługi nie ma w cenniku). */
    public record ServiceRow(TravelService service, BigDecimal currentPrice) {
    }

    @GetMapping
    public String list(Model model) {
        return showList(model, new ServiceForm(), null);
    }

    @PostMapping
    public String create(@ModelAttribute("form") ServiceForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showList(model, form, null);
        }
        try {
            TravelService service = form.isClassified()
                    ? catalog.createService(form.getName(), form.getCategory(), form.getProviderId())
                    : catalog.createService(form.getName());
            FlashMessages.success(redirect, "Dodano usługę „" + service.getName()
                    + "”. Ustaw jej cenę, aby można ją było dodać do umowy.");
            return "redirect:/services";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        return showList(model, new ServiceForm(catalog.getService(id)), id);
    }

    @PostMapping("/{id}")
    public String rename(@PathVariable Long id, @ModelAttribute("form") ServiceForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        try {
            TravelService service = catalog.renameService(id, form.getName());
            FlashMessages.success(redirect, "Zapisano nazwę usługi „" + service.getName() + "”.");
            return "redirect:/services";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, id);
        }
    }

    /** Zmiana kategorii i wykonawcy usługi, niezależnie od zmiany nazwy. */
    @PostMapping("/{id}/classification")
    public String classify(@PathVariable Long id, @ModelAttribute ClassificationForm form, BindingResult result,
                           Locale locale, RedirectAttributes redirect) {
        String name = catalog.getService(id).getName();
        if (result.hasErrors()) {
            FlashMessages.error(redirect, "Kategoria usługi „" + name + "”: "
                    + messages.getMessage(result.getAllErrors().get(0), locale));
            return "redirect:/services";
        }
        try {
            TravelService service = catalog.classifyService(id, form.getCategory(), form.getProviderId());
            FlashMessages.success(redirect, service.isClassified()
                    ? "Usługa „" + name + "”: kategoria „" + service.getCategory().displayName()
                    + "”, wykonawca „" + service.getProvider().getName() + "”."
                    : "Usługa „" + name + "” nie ma już kategorii ani wykonawcy.");
        } catch (IllegalArgumentException e) {
            FlashMessages.error(redirect, "Kategoria usługi „" + name + "”: " + e.getMessage());
        }
        return "redirect:/services";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String name = catalog.getService(id).getName();
            catalog.deleteService(id);
            FlashMessages.success(redirect, "Usunięto usługę „" + name + "” razem z jej ceną.");
        } catch (EntityInUseException e) {
            FlashMessages.error(redirect, e.getMessage());
        }
        return "redirect:/services";
    }

    @PostMapping("/{id}/price")
    public String setPrice(@PathVariable Long id, @ModelAttribute PriceForm form, BindingResult result,
                           Locale locale, RedirectAttributes redirect) {
        String name = catalog.getService(id).getName();
        if (result.hasErrors()) {
            FlashMessages.error(redirect, "Cena usługi „" + name + "”: "
                    + messages.getMessage(result.getAllErrors().get(0), locale));
            return "redirect:/services";
        }
        try {
            PriceListEntry entry = catalog.setPrice(id, form.getUnitPrice());
            FlashMessages.success(redirect, "Ustawiono cenę usługi „" + name + "”: "
                    + format.money(entry.getUnitPrice()) + ". Zawarte umowy zachowują dotychczasowe ceny.");
        } catch (IllegalArgumentException e) {
            FlashMessages.error(redirect, "Cena usługi „" + name + "”: " + e.getMessage());
        }
        return "redirect:/services";
    }

    @PostMapping("/{id}/price/delete")
    public String removePrice(@PathVariable Long id, RedirectAttributes redirect) {
        String name = catalog.getService(id).getName();
        catalog.removePrice(id);
        FlashMessages.success(redirect, "Usługa „" + name + "” nie jest już w cenniku.");
        return "redirect:/services";
    }

    private String showList(Model model, ServiceForm form, Long editedId) {
        Map<Long, BigDecimal> prices = catalog.findPriceList().stream()
                .collect(Collectors.toMap(entry -> entry.getService().getId(), PriceListEntry::getUnitPrice));
        List<ServiceRow> rows = catalog.findAllServices().stream()
                .map(service -> new ServiceRow(service, prices.get(service.getId())))
                .toList();
        model.addAttribute("rows", rows);
        model.addAttribute("categories", ServiceCategory.forServices());
        model.addAttribute("providers", providers.findAll());
        model.addAttribute("form", form);
        model.addAttribute("editedId", editedId);
        return VIEW;
    }
}

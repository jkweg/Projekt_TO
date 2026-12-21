package pl.agh.to.biuropodrozy.provider;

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
import pl.agh.to.biuropodrozy.web.FlashMessages;

/** Lista wykonawców usług z formularzem dodawania i zmiany danych. */
@Controller
@RequestMapping("/providers")
public class ProviderController {

    private static final String VIEW = "providers/list";

    private final ServiceProviderService providers;

    public ProviderController(ServiceProviderService providers) {
        this.providers = providers;
    }

    @GetMapping
    public String list(Model model) {
        return showList(model, new ProviderForm(), null);
    }

    @PostMapping
    public String create(@ModelAttribute("form") ProviderForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showList(model, form, null);
        }
        try {
            ServiceProvider provider = providers.create(form.getName(), form.getType());
            FlashMessages.success(redirect, "Dodano wykonawcę „" + provider.getName() + "”.");
            return "redirect:/providers";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        return showList(model, new ProviderForm(providers.get(id)), id);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @ModelAttribute("form") ProviderForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showList(model, form, id);
        }
        try {
            ServiceProvider provider = providers.update(id, form.getName(), form.getType());
            FlashMessages.success(redirect, "Zapisano dane wykonawcy „" + provider.getName() + "”.");
            return "redirect:/providers";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, id);
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String name = providers.get(id).getName();
            providers.delete(id);
            FlashMessages.success(redirect, "Usunięto wykonawcę „" + name + "”.");
        } catch (EntityInUseException e) {
            FlashMessages.error(redirect, e.getMessage());
        }
        return "redirect:/providers";
    }

    private String showList(Model model, ProviderForm form, Long editedId) {
        model.addAttribute("providers", providers.findAll());
        model.addAttribute("providerTypes", ProviderType.values());
        model.addAttribute("form", form);
        model.addAttribute("editedId", editedId);
        return VIEW;
    }
}

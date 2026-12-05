package pl.agh.to.biuropodrozy.agency;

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
import pl.agh.to.biuropodrozy.web.NameForm;

/** Lista biur z formularzem dodawania i zmiany nazwy. */
@Controller
@RequestMapping("/agencies")
public class TravelAgencyController {

    private static final String VIEW = "agencies/list";

    private final TravelAgencyService agencies;

    public TravelAgencyController(TravelAgencyService agencies) {
        this.agencies = agencies;
    }

    @GetMapping
    public String list(Model model) {
        return showList(model, new NameForm(), null);
    }

    @PostMapping
    public String create(@ModelAttribute("form") NameForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        try {
            TravelAgency agency = agencies.create(form.getName());
            FlashMessages.success(redirect, "Dodano biuro „" + agency.getName() + "”.");
            return "redirect:/agencies";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        return showList(model, new NameForm(agencies.get(id).getName()), id);
    }

    @PostMapping("/{id}")
    public String rename(@PathVariable Long id, @ModelAttribute("form") NameForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        try {
            TravelAgency agency = agencies.rename(id, form.getName());
            FlashMessages.success(redirect, "Zapisano nazwę biura „" + agency.getName() + "”.");
            return "redirect:/agencies";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, id);
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String name = agencies.get(id).getName();
            agencies.delete(id);
            FlashMessages.success(redirect, "Usunięto biuro „" + name + "”.");
        } catch (EntityInUseException e) {
            FlashMessages.error(redirect, e.getMessage());
        }
        return "redirect:/agencies";
    }

    private String showList(Model model, NameForm form, Long editedId) {
        model.addAttribute("agencies", agencies.findAll());
        model.addAttribute("form", form);
        model.addAttribute("editedId", editedId);
        return VIEW;
    }
}

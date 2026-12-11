package pl.agh.to.biuropodrozy.person;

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

/** Lista osób (klientów i osób towarzyszących) z formularzem dodawania i zmiany danych. */
@Controller
@RequestMapping("/people")
public class PersonController {

    private static final String VIEW = "people/list";

    private final PersonService people;

    public PersonController(PersonService people) {
        this.people = people;
    }

    @GetMapping
    public String list(Model model) {
        return showList(model, new PersonForm(), null);
    }

    @PostMapping
    public String create(@ModelAttribute("form") PersonForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        try {
            Person person = people.create(form.getFirstName(), form.getLastName());
            FlashMessages.success(redirect, "Dodano osobę: " + person.fullName() + ".");
            return "redirect:/people";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        return showList(model, new PersonForm(people.get(id)), id);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @ModelAttribute("form") PersonForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        try {
            Person person = people.changeName(id, form.getFirstName(), form.getLastName());
            FlashMessages.success(redirect, "Zapisano dane osoby: " + person.fullName() + ".");
            return "redirect:/people";
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showList(model, form, id);
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String fullName = people.get(id).fullName();
            people.delete(id);
            FlashMessages.success(redirect, "Usunięto osobę: " + fullName + ".");
        } catch (EntityInUseException e) {
            FlashMessages.error(redirect, e.getMessage());
        }
        return "redirect:/people";
    }

    private String showList(Model model, PersonForm form, Long editedId) {
        model.addAttribute("people", people.findAll());
        model.addAttribute("form", form);
        model.addAttribute("editedId", editedId);
        return VIEW;
    }
}

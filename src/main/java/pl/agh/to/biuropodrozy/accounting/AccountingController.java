package pl.agh.to.biuropodrozy.accounting;

import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.agh.to.biuropodrozy.contract.PaymentStatus;
import pl.agh.to.biuropodrozy.contract.TravelContract;
import pl.agh.to.biuropodrozy.web.FlashMessages;
import pl.agh.to.biuropodrozy.web.ViewFormat;

/**
 * Księgowość: zestawienie rozliczeń umów, rozliczenie jednej umowy i rejestr wpłat.
 */
@Controller
@RequestMapping("/accounting")
public class AccountingController {

    private final AccountingService accounting;
    private final MessageSource messages;
    private final ViewFormat format;

    public AccountingController(AccountingService accounting, MessageSource messages, ViewFormat format) {
        this.accounting = accounting;
        this.messages = messages;
        this.format = format;
    }

    @GetMapping
    public String list(@RequestParam(required = false) PaymentStatus status, Model model) {
        List<TravelContract> statements = accounting.statements(status);
        model.addAttribute("statements", statements);
        model.addAttribute("totals", accounting.totals(statements));
        model.addAttribute("statuses", PaymentStatus.values());
        model.addAttribute("selectedStatus", status);
        return "accounting/list";
    }

    @GetMapping("/contracts/{id}")
    public String details(@PathVariable Long id, Model model) {
        model.addAttribute("contract", accounting.statement(id));
        model.addAttribute("form", new PaymentForm());
        return "accounting/details";
    }

    @PostMapping("/contracts/{id}/payments")
    public String recordPayment(@PathVariable Long id, @ModelAttribute("form") PaymentForm form,
                                BindingResult result, Locale locale, RedirectAttributes redirect) {
        String target = "redirect:/accounting/contracts/" + id;
        if (result.hasErrors()) {
            FlashMessages.error(redirect, "Wpłata: " + messages.getMessage(result.getAllErrors().get(0), locale));
            return target;
        }
        try {
            TravelContract contract = accounting.recordPayment(id, form.getAmount(), form.getPaidOn(),
                    form.getDescription());
            FlashMessages.success(redirect, "Zaksięgowano wpłatę " + format.money(form.getAmount())
                    + " na umowę " + contract.getNumber() + ". Saldo: " + format.money(contract.balance()) + ".");
        } catch (IllegalArgumentException e) {
            FlashMessages.error(redirect, "Wpłata: " + e.getMessage());
        }
        return target;
    }

    @PostMapping("/contracts/{id}/payments/{paymentId}/delete")
    public String removePayment(@PathVariable Long id, @PathVariable Long paymentId, RedirectAttributes redirect) {
        TravelContract contract = accounting.removePayment(id, paymentId);
        FlashMessages.success(redirect, "Usunięto wpłatę z umowy " + contract.getNumber()
                + ". Saldo: " + format.money(contract.balance()) + ".");
        return "redirect:/accounting/contracts/" + id;
    }
}

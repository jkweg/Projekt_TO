package pl.agh.to.biuropodrozy.contract;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.TravelService;
import pl.agh.to.biuropodrozy.contract.ContractForm.ItemRow;
import pl.agh.to.biuropodrozy.person.PersonService;
import pl.agh.to.biuropodrozy.web.FlashMessages;
import pl.agh.to.biuropodrozy.web.ViewFormat;

/**
 * Zestawienie umów, szczegóły umowy oraz formularz zawarcia i zmiany umowy.
 */
@Controller
@RequestMapping("/contracts")
public class ContractController {

    private static final String FORM_VIEW = "contracts/form";

    private final ContractService contracts;
    private final TravelAgencyService agencies;
    private final PersonService people;
    private final CatalogService catalog;
    private final ViewFormat format;

    public ContractController(ContractService contracts, TravelAgencyService agencies, PersonService people,
                              CatalogService catalog, ViewFormat format) {
        this.contracts = contracts;
        this.agencies = agencies;
        this.people = people;
        this.catalog = catalog;
        this.format = format;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("contracts", contracts.findAll());
        return "contracts/list";
    }

    @GetMapping("/{id}")
    public String details(@PathVariable Long id, Model model) {
        model.addAttribute("contract", contracts.get(id));
        return "contracts/details";
    }

    @GetMapping("/new")
    public String newContract(Model model) {
        ContractForm form = new ContractForm();
        form.setItems(serviceRows(null));
        return showForm(model, form, null);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") ContractForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showForm(model, form, null);
        }
        try {
            TravelContract contract = contracts.create(form.toDraft());
            FlashMessages.success(redirect, "Zawarto umowę " + contract.getNumber() + ".");
            return "redirect:/contracts/" + contract.getId();
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showForm(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        TravelContract contract = contracts.get(id);
        ContractForm form = ContractForm.of(contract);
        form.setItems(serviceRows(contract));
        return showForm(model, form, id);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") ContractForm form,
                         BindingResult result, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showForm(model, form, id);
        }
        try {
            TravelContract contract = contracts.update(id, form.toDraft());
            FlashMessages.success(redirect, "Zapisano zmiany umowy " + contract.getNumber() + ".");
            return "redirect:/contracts/" + id;
        } catch (IllegalArgumentException e) {
            result.reject("domain", e.getMessage());
            return showForm(model, form, id);
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        String number = contracts.get(id).getNumber();
        contracts.delete(id);
        FlashMessages.success(redirect, "Usunięto umowę " + number + ".");
        return "redirect:/contracts";
    }

    private String showForm(Model model, ContractForm form, Long editedId) {
        model.addAttribute("form", form);
        model.addAttribute("editedId", editedId);
        model.addAttribute("agencies", agencies.findAll());
        model.addAttribute("people", people.findAll());
        model.addAttribute("holidayTypes", HolidayType.values());
        return FORM_VIEW;
    }

    /**
     * Wiersze usług formularza: usługi z cennika oraz usługi już zamówione w umowie (także te,
     * które straciły cenę). Zamówione usługi mają wpisane ilości i zapisaną cenę umowy.
     */
    private List<ItemRow> serviceRows(TravelContract contract) {
        Map<Long, ServiceInfo> rows = new LinkedHashMap<>();
        for (PriceListEntry entry : catalog.findPriceList()) {
            TravelService service = entry.getService();
            rows.put(service.getId(), new ServiceInfo(service, entry.getUnitPrice()));
        }
        if (contract != null) {
            for (ContractItem item : contract.getItems()) {
                TravelService service = item.getService();
                ServiceInfo info = rows.computeIfAbsent(service.getId(), key -> new ServiceInfo(service, null));
                info.add(item);
            }
        }
        Collator polish = Collator.getInstance(Locale.of("pl", "PL"));
        return rows.values().stream()
                .sorted(Comparator.comparing(info -> info.service.getName(), polish))
                .map(this::toRow)
                .toList();
    }

    private ItemRow toRow(ServiceInfo info) {
        List<String> prices = new ArrayList<>();
        prices.add(info.currentPrice == null ? "poza cennikiem" : "cennik: " + format.money(info.currentPrice));
        if (info.included != null) {
            prices.add("w cenie na umowie: " + format.money(info.included.getAgreedUnitPrice()));
        }
        if (info.extra != null) {
            prices.add("dodatkowo na umowie: " + format.money(info.extra.getAgreedUnitPrice()));
        }
        return new ItemRow(info.service.getId(), info.service.getName(), String.join("; ", prices),
                info.included == null ? null : info.included.getQuantity(),
                info.extra == null ? null : info.extra.getQuantity());
    }

    /** Usługa, jej bieżąca cena oraz pozycje umowy w obu sposobach rozliczenia. */
    private static final class ServiceInfo {

        private final TravelService service;
        private final BigDecimal currentPrice;
        private ContractItem included;
        private ContractItem extra;

        private ServiceInfo(TravelService service, BigDecimal currentPrice) {
            this.service = service;
            this.currentPrice = currentPrice;
        }

        private void add(ContractItem item) {
            if (item.getCharge() == ItemCharge.INCLUDED) {
                included = item;
            } else {
                extra = item;
            }
        }
    }
}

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
import pl.agh.to.biuropodrozy.agency.TravelAgencyService;
import pl.agh.to.biuropodrozy.catalog.CatalogService;
import pl.agh.to.biuropodrozy.catalog.PriceListEntry;
import pl.agh.to.biuropodrozy.catalog.ServiceCategory;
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

    /** Przykładowa wysokość portfela pasażera podpowiadana w nowej umowie (z zadania m2). */
    private static final BigDecimal SUGGESTED_PASSENGER_WALLET = new BigDecimal("1000");

    private final ContractService contracts;
    private final TravelAgencyService agencies;
    private final PersonService people;
    private final CatalogService catalog;
    private final ViewFormat format;
    private final MessageSource messages;

    public ContractController(ContractService contracts, TravelAgencyService agencies, PersonService people,
                              CatalogService catalog, ViewFormat format, MessageSource messages) {
        this.messages = messages;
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
        TravelContract contract = contracts.get(id);
        model.addAttribute("contract", contract);
        model.addAttribute("orderable", orderableExtras(contract));
        return "contracts/details";
    }

    /** Usługa, którą można dozamówić do umowy, razem z bieżącą ceną z cennika. */
    public record OrderableService(TravelService service, BigDecimal price) {
    }

    /**
     * Usługi z cennika, które można dozamówić jako dodatkowo płatne w formie wypoczynku tej umowy:
     * usługi bez kategorii oraz te, których reguła dopuszcza usługę płatną.
     */
    private List<OrderableService> orderableExtras(TravelContract contract) {
        return catalog.findPriceList().stream()
                .filter(entry -> !entry.getService().isClassified() || contract.getHolidayType()
                        .ruleFor(entry.getService().getCategory()).allows(ItemCharge.EXTRA))
                .map(entry -> new OrderableService(entry.getService(), entry.getUnitPrice()))
                .toList();
    }

    @PostMapping("/{id}/extras")
    public String orderExtra(@PathVariable Long id, @ModelAttribute ExtraOrderForm form, BindingResult result,
                             Locale locale, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            FlashMessages.error(redirect, "Zamówienie usługi: " + messages.getMessage(result.getAllErrors().get(0), locale));
            return "redirect:/contracts/" + id;
        }
        try {
            TravelContract contract = contracts.orderExtra(id, form.getServiceId(),
                    form.getQuantity() == null ? 0 : form.getQuantity());
            ContractItem item = contract.findItem(catalog.getService(form.getServiceId()), ItemCharge.EXTRA);
            FlashMessages.success(redirect, "Zamówiono usługę „" + item.getServiceName() + "” (razem "
                    + item.getQuantity() + " szt. po " + format.money(item.getAgreedUnitPrice())
                    + "). Należność: " + format.money(contract.totalAmount()) + ".");
        } catch (IllegalArgumentException e) {
            FlashMessages.error(redirect, "Zamówienie usługi: " + e.getMessage());
        }
        return "redirect:/contracts/" + id;
    }

    @PostMapping("/{id}/items/{itemId}/delete")
    public String cancelExtra(@PathVariable Long id, @PathVariable Long itemId, RedirectAttributes redirect) {
        try {
            TravelContract contract = contracts.cancelExtra(id, itemId);
            FlashMessages.success(redirect, "Wycofano usługę dodatkową. Należność: "
                    + format.money(contract.totalAmount()) + ".");
        } catch (IllegalArgumentException e) {
            FlashMessages.error(redirect, "Wycofanie usługi: " + e.getMessage());
        }
        return "redirect:/contracts/" + id;
    }

    @GetMapping("/new")
    public String newContract(Model model) {
        ContractForm form = new ContractForm();
        form.setPassengerWallet(SUGGESTED_PASSENGER_WALLET);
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
        try {
            contracts.delete(id);
            FlashMessages.success(redirect, "Usunięto umowę " + number + ".");
            return "redirect:/contracts";
        } catch (IllegalArgumentException e) {
            FlashMessages.error(redirect, e.getMessage());
            return "redirect:/contracts/" + id;
        }
    }

    private String showForm(Model model, ContractForm form, Long editedId) {
        model.addAttribute("form", form);
        model.addAttribute("editedId", editedId);
        model.addAttribute("agencies", agencies.findAll());
        model.addAttribute("people", people.findAll());
        model.addAttribute("holidayTypes", HolidayType.values());
        model.addAttribute("hints", serviceHints());
        return FORM_VIEW;
    }

    /**
     * Podpowiedź przy usłudze w formularzu: kategoria, wykonawca i reguła oferty dla każdej formy
     * wypoczynku. Formularz pokazuje regułę wybranej formy; zapis i tak sprawdza ją po stronie serwera.
     */
    public record ServiceHint(String category, String provider,
                              String allInclusive, String cruise, String dynamicPackage) {

        private static final String NONE = "–";

        /** Reguła dla formy wypoczynku albo „–”, gdy forma nie jest wybrana lub usługa nie ma kategorii. */
        public String ruleFor(HolidayType type) {
            if (type == null) {
                return NONE;
            }
            return switch (type) {
                case ALL_INCLUSIVE -> allInclusive;
                case CRUISE -> cruise;
                case DYNAMIC_PACKAGE -> dynamicPackage;
            };
        }
    }

    private Map<Long, ServiceHint> serviceHints() {
        return catalog.findAllServices().stream().collect(Collectors.toMap(
                TravelService::getId, ContractController::hintFor, (a, b) -> a, LinkedHashMap::new));
    }

    private static ServiceHint hintFor(TravelService service) {
        ServiceCategory category = service.getCategory();
        if (category == null) {
            return new ServiceHint("bez kategorii", "", "–", "–", "–");
        }
        return new ServiceHint(category.displayName(), service.getProvider().getName(),
                HolidayType.ALL_INCLUSIVE.ruleFor(category).description(),
                HolidayType.CRUISE.ruleFor(category).description(),
                HolidayType.DYNAMIC_PACKAGE.ruleFor(category).description());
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

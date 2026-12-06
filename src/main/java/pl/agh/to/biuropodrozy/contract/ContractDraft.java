package pl.agh.to.biuropodrozy.contract;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Dane umowy wprowadzone przez użytkownika (tworzenie i edycja).
 * Powiązane obiekty są wskazane identyfikatorami, a pozycje zawierają tylko usługę, ilość
 * i sposób rozliczenia: cenę jednostkową ustala backend na podstawie cennika.
 */
public record ContractDraft(
        String number,
        Long agencyId,
        Long clientId,
        HolidayType holidayType,
        LocalDate startDate,
        LocalDate endDate,
        String place,
        BigDecimal basePrice,
        List<Long> companionIds,
        List<ItemLine> items) {

    public ContractDraft {
        companionIds = companionIds == null ? List.of() : List.copyOf(companionIds);
        items = items == null ? List.of() : List.copyOf(items);
    }

    /** Wybrana usługa: identyfikator, ilość jednostek łącznie i sposób rozliczenia. */
    public record ItemLine(Long serviceId, int quantity, ItemCharge charge) {
    }
}

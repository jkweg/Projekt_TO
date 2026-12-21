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
        BigDecimal passengerWallet,
        List<Long> companionIds,
        List<ItemLine> items) {

    /** Umowa bez portfela pasażera (kształt z m1; portfel 0 zł). */
    public ContractDraft(String number, Long agencyId, Long clientId, HolidayType holidayType,
                         LocalDate startDate, LocalDate endDate, String place, BigDecimal basePrice,
                         List<Long> companionIds, List<ItemLine> items) {
        this(number, agencyId, clientId, holidayType, startDate, endDate, place, basePrice, null,
                companionIds, items);
    }

    public ContractDraft {
        passengerWallet = passengerWallet == null ? BigDecimal.ZERO : passengerWallet;
        companionIds = companionIds == null ? List.of() : List.copyOf(companionIds);
        items = items == null ? List.of() : List.copyOf(items);
    }

    /** Wybrana usługa: identyfikator, ilość jednostek łącznie i sposób rozliczenia. */
    public record ItemLine(Long serviceId, int quantity, ItemCharge charge) {
    }
}

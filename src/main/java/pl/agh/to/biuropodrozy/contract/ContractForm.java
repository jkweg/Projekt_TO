package pl.agh.to.biuropodrozy.contract;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import pl.agh.to.biuropodrozy.contract.ContractDraft.ItemLine;
import pl.agh.to.biuropodrozy.person.Person;

/**
 * Formularz tworzenia i edycji umowy. Formularz sprawdza tylko typy wartości i zakres ilości;
 * reguły biznesowe (wymagane pola, termin, uczestnicy, ceny) sprawdza model dziedziny przy zapisie.
 *
 * <p>Każda usługa ma w formularzu jeden wiersz z dwiema ilościami: „w cenie” i „dodatkowo płatna”.
 * Ilość 0 lub puste pole oznacza brak pozycji z danym sposobem rozliczenia.
 */
public class ContractForm {

    private String number;
    private Long agencyId;
    private Long clientId;
    private HolidayType holidayType;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
    private String place;
    private BigDecimal basePrice;
    private BigDecimal passengerWallet;
    private List<Long> companionIds = new ArrayList<>();
    private List<@Valid ItemRow> items = new ArrayList<>();

    /** Dane zapisanej umowy do edycji; wiersze usług uzupełnia kontroler. */
    static ContractForm of(TravelContract contract) {
        ContractForm form = new ContractForm();
        form.number = contract.getNumber();
        form.agencyId = contract.getAgency().getId();
        form.clientId = contract.getClient().getId();
        form.holidayType = contract.getHolidayType();
        form.startDate = contract.getPeriod().startDate();
        form.endDate = contract.getPeriod().endDate();
        form.place = contract.getPlace();
        form.basePrice = contract.getBasePrice();
        form.passengerWallet = contract.getPassengerWallet();
        form.companionIds = new ArrayList<>(contract.getCompanions().stream().map(Person::getId).toList());
        return form;
    }

    ContractDraft toDraft() {
        List<ItemLine> lines = new ArrayList<>();
        for (ItemRow row : items) {
            if (isPositive(row.includedQuantity)) {
                lines.add(new ItemLine(row.serviceId, row.includedQuantity, ItemCharge.INCLUDED));
            }
            if (isPositive(row.extraQuantity)) {
                lines.add(new ItemLine(row.serviceId, row.extraQuantity, ItemCharge.EXTRA));
            }
        }
        // Portfel pasażera ma tylko wycieczkowiec; dla innych form pole jest w formularzu ukryte.
        BigDecimal wallet = holidayType != null && holidayType.hasPassengerWallet() ? passengerWallet : null;
        return new ContractDraft(number, agencyId, clientId, holidayType, startDate, endDate, place, basePrice,
                wallet, companionIds, lines);
    }

    private static boolean isPositive(Integer quantity) {
        return quantity != null && quantity > 0;
    }

    /**
     * Wiersz usługi. Nazwa i opis ceny służą tylko do wyświetlenia formularza po błędzie;
     * cenę pozycji zawsze ustala backend (bieżący cennik albo cena zapisana w umowie).
     */
    public static class ItemRow {

        private Long serviceId;
        private String serviceName;
        private String priceInfo;
        @Min(value = 0, message = "Ilość usługi nie może być ujemna.")
        @Max(value = ContractItem.MAX_QUANTITY, message = "Ilość usługi może wynosić najwyżej 9999.")
        private Integer includedQuantity;
        @Min(value = 0, message = "Ilość usługi nie może być ujemna.")
        @Max(value = ContractItem.MAX_QUANTITY, message = "Ilość usługi może wynosić najwyżej 9999.")
        private Integer extraQuantity;

        public ItemRow() {
        }

        ItemRow(Long serviceId, String serviceName, String priceInfo, Integer includedQuantity,
                Integer extraQuantity) {
            this.serviceId = serviceId;
            this.serviceName = serviceName;
            this.priceInfo = priceInfo;
            this.includedQuantity = includedQuantity;
            this.extraQuantity = extraQuantity;
        }

        public Long getServiceId() {
            return serviceId;
        }

        public void setServiceId(Long serviceId) {
            this.serviceId = serviceId;
        }

        public String getServiceName() {
            return serviceName;
        }

        public void setServiceName(String serviceName) {
            this.serviceName = serviceName;
        }

        public String getPriceInfo() {
            return priceInfo;
        }

        public void setPriceInfo(String priceInfo) {
            this.priceInfo = priceInfo;
        }

        public Integer getIncludedQuantity() {
            return includedQuantity;
        }

        public void setIncludedQuantity(Integer includedQuantity) {
            this.includedQuantity = includedQuantity;
        }

        public Integer getExtraQuantity() {
            return extraQuantity;
        }

        public void setExtraQuantity(Integer extraQuantity) {
            this.extraQuantity = extraQuantity;
        }
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public Long getAgencyId() {
        return agencyId;
    }

    public void setAgencyId(Long agencyId) {
        this.agencyId = agencyId;
    }

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public HolidayType getHolidayType() {
        return holidayType;
    }

    public void setHolidayType(HolidayType holidayType) {
        this.holidayType = holidayType;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public String getPlace() {
        return place;
    }

    public void setPlace(String place) {
        this.place = place;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice;
    }

    public BigDecimal getPassengerWallet() {
        return passengerWallet;
    }

    public void setPassengerWallet(BigDecimal passengerWallet) {
        this.passengerWallet = passengerWallet;
    }

    public List<Long> getCompanionIds() {
        return companionIds;
    }

    public void setCompanionIds(List<Long> companionIds) {
        this.companionIds = companionIds == null ? new ArrayList<>() : companionIds;
    }

    public List<ItemRow> getItems() {
        return items;
    }

    public void setItems(List<ItemRow> items) {
        this.items = items == null ? new ArrayList<>() : items;
    }
}

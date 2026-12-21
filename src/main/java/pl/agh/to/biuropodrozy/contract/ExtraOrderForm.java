package pl.agh.to.biuropodrozy.contract;

/** Zamówienie usługi dodatkowej w zawartej umowie: usługa i ilość jednostek. */
public class ExtraOrderForm {

    private Long serviceId;
    private Integer quantity = 1;

    public Long getServiceId() {
        return serviceId;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}

package pl.agh.to.biuropodrozy.catalog;

import java.math.BigDecimal;

/** Nowa cena jednostkowa usługi w cenniku. Zakres i dokładność sprawdza {@link PriceListEntry}. */
public class PriceForm {

    private BigDecimal unitPrice;

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
}

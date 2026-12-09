package nabz.domain;

/** A medicine given to a patient. The price of that day is saved, so later price changes do not change old bills. */
public class DispensedItem {
    private final int itemNo;
    private final Medicine medicine;
    private final int quantity;
    private final long unitPrice;

    public DispensedItem(int itemNo, Medicine medicine, int quantity, long unitPrice) {
        this.itemNo = itemNo;
        this.medicine = medicine;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public long getAmount() { return quantity * unitPrice; }

    public int getItemNo() { return itemNo; }
    public Medicine getMedicine() { return medicine; }
    public int getQuantity() { return quantity; }
    public long getUnitPrice() { return unitPrice; }
}

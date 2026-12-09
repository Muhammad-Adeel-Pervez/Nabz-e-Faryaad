package nabz.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** The record that the pharmacist gave the medicines of one prescription to the patient. */
public class Dispensing {
    private final Prescription prescription;
    private final User pharmacist;
    private final LocalDateTime dispensedAt;
    private final List<DispensedItem> items = new ArrayList<>();

    public Dispensing(Prescription prescription, User pharmacist, LocalDateTime dispensedAt) {
        this.prescription = prescription;
        this.pharmacist = pharmacist;
        this.dispensedAt = dispensedAt;
    }

    public DispensedItem addItem(Medicine medicine, int quantity, long unitPrice) {
        DispensedItem item = new DispensedItem(items.size() + 1, medicine, quantity, unitPrice);
        items.add(item);
        return item;
    }

    public long getTotal() { return items.stream().mapToLong(DispensedItem::getAmount).sum(); }

    public Prescription getPrescription() { return prescription; }
    public User getPharmacist() { return pharmacist; }
    public LocalDateTime getDispensedAt() { return dispensedAt; }
    public List<DispensedItem> getItems() { return new ArrayList<>(items); }
}

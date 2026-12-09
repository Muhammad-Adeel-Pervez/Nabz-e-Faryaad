package nabz.domain;

import nabz.exception.ValidationException;

public class InvoiceLine {
    private final String description;
    private final int quantity;
    private final long unitPrice;

    public InvoiceLine(String description, int quantity, long unitPrice) {
        if (description == null || description.isBlank() || description.length() > 150) {
            throw new ValidationException("Bill line description is required.");
        }
        if (quantity < 1 || unitPrice < 0) {
            throw new ValidationException("Bill line quantity must be 1 or more and the price cannot be negative.");
        }
        this.description = description.trim();
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public long getAmount() { return quantity * unitPrice; }

    public String getDescription() { return description; }
    public int getQuantity() { return quantity; }
    public long getUnitPrice() { return unitPrice; }
}

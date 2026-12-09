package nabz.domain;

import nabz.exception.ValidationException;

/** A medicine of the clinic pharmacy. It protects its own stock: the stock can never be below zero (Information Expert). */
public class Medicine {
    private final int medicineId;
    private String name;
    private long unitPrice;
    private int stock;
    private int reorderLevel;
    private boolean active = true;

    public Medicine(int medicineId, String name, long unitPrice, int stock, int reorderLevel) {
        this.medicineId = medicineId;
        update(name, unitPrice, reorderLevel);
        if (stock < 0 || stock > 10_000_000) {
            throw new ValidationException("Stock must be a number from 0 to 10,000,000.");
        }
        this.stock = stock;
    }

    public final void update(String name, long unitPrice, int reorderLevel) {
        if (name == null || name.isBlank() || name.trim().length() > 100) {
            throw new ValidationException("Medicine name is required (up to 100 characters).");
        }
        if (unitPrice < 0 || unitPrice > 10_000_000) {
            throw new ValidationException("Price must be a whole number of rupees (0 or more).");
        }
        if (reorderLevel < 0 || reorderLevel > 1_000_000) {
            throw new ValidationException("Reorder level must be 0 or more.");
        }
        this.name = name.trim();
        this.unitPrice = unitPrice;
        this.reorderLevel = reorderLevel;
    }

    public void addStock(int quantity) {
        if (quantity < 1) {
            throw new ValidationException("Quantity must be at least 1.");
        }
        stock = Math.addExact(stock, quantity);
    }

    public void removeStock(int quantity) {
        if (quantity < 1) {
            throw new ValidationException("Quantity must be at least 1.");
        }
        if (quantity > stock) {
            throw new ValidationException("Only " + stock + " of " + name + " are in stock.");
        }
        stock -= quantity;
    }

    /** Used only to undo a change in memory when saving to the database failed. */
    public void restoreStock(int stock) { this.stock = stock; }

    public boolean isLow() { return stock <= reorderLevel; }

    public void activate() { active = true; }

    public void deactivate() { active = false; }

    public int getMedicineId() { return medicineId; }
    public String getName() { return name; }
    public long getUnitPrice() { return unitPrice; }
    public int getStock() { return stock; }
    public int getReorderLevel() { return reorderLevel; }
    public boolean isActive() { return active; }

    @Override
    public String toString() { return name; }
}

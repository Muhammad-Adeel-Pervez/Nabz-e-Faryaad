package nabz.domain;

import java.time.LocalDateTime;

/** One line of the stock history: who changed the stock of which medicine, by how much, and why. */
public class StockMovement {
    private final int movementId;
    private final Medicine medicine;
    private final int quantityChange;
    private final StockReason reason;
    private final String note;
    private final LocalDateTime movedAt;
    private final User user;

    public StockMovement(int movementId, Medicine medicine, int quantityChange, StockReason reason, String note,
                         LocalDateTime movedAt, User user) {
        this.movementId = movementId;
        this.medicine = medicine;
        this.quantityChange = quantityChange;
        this.reason = reason;
        this.note = note;
        this.movedAt = movedAt;
        this.user = user;
    }

    public int getMovementId() { return movementId; }
    public Medicine getMedicine() { return medicine; }
    public int getQuantityChange() { return quantityChange; }
    public StockReason getReason() { return reason; }
    public String getNote() { return note; }
    public LocalDateTime getMovedAt() { return movedAt; }
    public User getUser() { return user; }
}

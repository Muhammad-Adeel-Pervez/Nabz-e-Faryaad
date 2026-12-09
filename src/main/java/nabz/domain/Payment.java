package nabz.domain;

import java.time.LocalDateTime;

public class Payment {
    private final int paymentId;
    private final long amount;
    private final PaymentMethod method;
    private final LocalDateTime paidAt;
    private final User receivedBy;

    public Payment(int paymentId, long amount, PaymentMethod method, LocalDateTime paidAt, User receivedBy) {
        this.paymentId = paymentId;
        this.amount = amount;
        this.method = method;
        this.paidAt = paidAt;
        this.receivedBy = receivedBy;
    }

    public int getPaymentId() { return paymentId; }
    public long getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public User getReceivedBy() { return receivedBy; }
}

package nabz.domain;

import nabz.exception.ValidationException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The bill of one visit. It contains its lines and payments (Creator) and works out its own totals (Information Expert).
 * Status is never saved: it is always worked out from the lines, the discount and the payments, so it cannot be wrong.
 */
public class Invoice {
    private final int invoiceId;
    private final Appointment appointment;
    private final LocalDateTime createdAt;
    private final int discountPercent;
    private final User createdBy;
    private boolean cancelled;
    private final List<InvoiceLine> lines = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();

    public Invoice(int invoiceId, Appointment appointment, LocalDateTime createdAt, int discountPercent, User createdBy) {
        if (appointment == null) {
            throw new ValidationException("A bill needs a visit.");
        }
        if (discountPercent < 0 || discountPercent > 100) {
            throw new ValidationException("Discount must be from 0 to 100 percent.");
        }
        this.invoiceId = invoiceId;
        this.appointment = appointment;
        this.createdAt = createdAt;
        this.discountPercent = discountPercent;
        this.createdBy = createdBy;
    }

    public InvoiceLine addLine(String description, int quantity, long unitPrice) {
        InvoiceLine line = new InvoiceLine(description, quantity, unitPrice);
        lines.add(line);
        return line;
    }

    /** Adds a payment. It must be more than zero and not more than what is still to pay. */
    public Payment addPayment(int paymentId, long amount, PaymentMethod method, LocalDateTime paidAt, User receivedBy) {
        if (cancelled) {
            throw new ValidationException("This bill is cancelled. No payment can be added.");
        }
        if (method == null) {
            throw new ValidationException("Please choose how the patient paid.");
        }
        if (amount < 1) {
            throw new ValidationException("Payment amount must be at least Rs 1.");
        }
        if (getBalance() == 0) {
            throw new ValidationException("This bill is already fully paid.");
        }
        if (amount > getBalance()) {
            throw new ValidationException("The patient only has to pay " + Money.format(getBalance()) + ".");
        }
        Payment p = new Payment(paymentId, amount, method, paidAt, receivedBy);
        payments.add(p);
        return p;
    }

    /** A bill with payments cannot be cancelled, because this program does not do refunds. */
    public void cancel() {
        if (cancelled) {
            throw new ValidationException("This bill is already cancelled.");
        }
        if (!payments.isEmpty()) {
            throw new ValidationException("This bill already has payments, so it cannot be cancelled.");
        }
        cancelled = true;
    }

    /** Used only to undo a payment in memory when saving it failed. */
    public void clearPayments() { payments.clear(); }

    public void restoreCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** Used when data is loaded: puts a saved payment back without the checks. */
    public void restorePayment(Payment p) { payments.add(p); }

    public long getSubtotal() { return lines.stream().mapToLong(InvoiceLine::getAmount).sum(); }

    public long getDiscountAmount() { return (getSubtotal() * discountPercent + 50) / 100; }

    public long getTotal() { return getSubtotal() - getDiscountAmount(); }

    public long getPaid() { return payments.stream().mapToLong(Payment::getAmount).sum(); }

    public long getBalance() { return cancelled ? 0 : getTotal() - getPaid(); }

    public InvoiceStatus getStatus() {
        if (cancelled) {
            return InvoiceStatus.CANCELLED;
        }
        if (getPaid() >= getTotal()) {
            return InvoiceStatus.PAID;
        }
        return getPaid() > 0 ? InvoiceStatus.PARTIAL : InvoiceStatus.UNPAID;
    }

    public String getInvoiceNo() { return String.format("INV-%05d", invoiceId); }

    public Document generateReceipt() {
        Document doc = new Document("Nabz e Faryaad Clinic - Bill " + getInvoiceNo());
        doc.addLine("Date: " + createdAt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")));
        doc.addLine("Patient: " + appointment.getPatient().getName() + "   Phone: " + appointment.getPatient().getPhone());
        doc.addLine("Doctor: " + appointment.getDoctor().getName());
        doc.addLine("");
        for (InvoiceLine l : lines) {
            doc.addLine(String.format("  %-44s %3d x %9s = %10s", l.getDescription(), l.getQuantity(),
                    Money.format(l.getUnitPrice()), Money.format(l.getAmount())));
        }
        doc.addLine("");
        doc.addLine("Subtotal: " + Money.format(getSubtotal()));
        if (discountPercent > 0) {
            doc.addLine("Discount (" + discountPercent + "%): -" + Money.format(getDiscountAmount()));
        }
        doc.addLine("TOTAL: " + Money.format(getTotal()));
        for (Payment p : payments) {
            doc.addLine("Paid " + Money.format(p.getAmount()) + " by " + p.getMethod() + " on "
                    + p.getPaidAt().format(DateTimeFormatter.ofPattern("dd MMM, HH:mm")));
        }
        doc.addLine("Balance to pay: " + Money.format(getBalance()));
        doc.addLine("Status: " + getStatus());
        return doc;
    }

    public int getInvoiceId() { return invoiceId; }
    public Appointment getAppointment() { return appointment; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public int getDiscountPercent() { return discountPercent; }
    public User getCreatedBy() { return createdBy; }
    public boolean isCancelled() { return cancelled; }
    public List<InvoiceLine> getLines() { return new ArrayList<>(lines); }
    public List<Payment> getPayments() { return new ArrayList<>(payments); }
}

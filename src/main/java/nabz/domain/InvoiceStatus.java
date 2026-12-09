package nabz.domain;

public enum InvoiceStatus {
    UNPAID("Unpaid"), PARTIAL("Partly paid"), PAID("Paid"), CANCELLED("Cancelled");

    private final String label;

    InvoiceStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() { return label; }
}

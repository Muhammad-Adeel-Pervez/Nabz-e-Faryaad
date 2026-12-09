package nabz.domain;

public enum PaymentMethod {
    CASH("Cash"),
    CARD("Card"),
    MOBILE_WALLET("Mobile wallet");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    @Override
    public String toString() { return label; }
}

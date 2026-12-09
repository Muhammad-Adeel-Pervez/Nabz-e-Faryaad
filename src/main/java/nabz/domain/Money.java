package nabz.domain;

/** Money is kept as whole rupees (a long number), so there are no rounding errors with decimals. */
public final class Money {
    private Money() {
    }

    public static String format(long rupees) {
        return String.format("Rs %,d", rupees);
    }
}

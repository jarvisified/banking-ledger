package ledger;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Helpers to convert between rupees (what people type) and paise (what the code stores). */
public final class Money {
    private Money() {
    }

    public static long rupees(long rupees) {
        return rupees * 100;
    }

    /** "250", "250.5" or "1,250.50" becomes paise. More than two decimals is rejected. */
    public static long parse(String text) {
        try {
            return new BigDecimal(text.trim().replace(",", ""))
                    .setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2)
                    .longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("invalid amount '" + text + "' (use at most 2 decimals, e.g. 250.50)");
        }
    }

    public static String format(long paise) {
        long abs = Math.abs(paise);
        return String.format(Locale.US, "%sINR %,d.%02d", paise < 0 ? "-" : "", abs / 100, abs % 100);
    }
}

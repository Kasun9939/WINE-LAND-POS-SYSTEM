package nz.kiwitill.desktop.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money helpers: NZ GST (15%, 3/23 of a GST-inclusive price), 10c cash rounding, formatting. */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    public static final BigDecimal TAX_INVOICE_THRESHOLD = new BigDecimal("200.00");
    public static final BigDecimal BUYER_DETAILS_THRESHOLD = new BigDecimal("1000.00");

    private Money() {
    }

    /** "$26.99", "-$3.50" */
    public static String fmt(BigDecimal amount) {
        if (amount == null) return "";
        BigDecimal a = amount.setScale(2, RoundingMode.HALF_UP);
        return (a.signum() < 0 ? "-$" : "$") + a.abs().toPlainString();
    }

    /** "+$0.01" for adjustments. */
    public static String signed(BigDecimal amount) {
        return (amount != null && amount.signum() > 0 ? "+" : "") + fmt(amount);
    }

    public static BigDecimal parse(String text) {
        String t = text == null ? "" : text.replace("$", "").replace(",", "").trim();
        if (t.isEmpty()) return null;
        try {
            return new BigDecimal(t).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static BigDecimal gstFromInclusive(BigDecimal inclusive) {
        return inclusive.multiply(BigDecimal.valueOf(3)).divide(BigDecimal.valueOf(23), 2, RoundingMode.HALF_UP);
    }

    /** Nearest 10c; an exact 5c rounds down (store policy). */
    public static BigDecimal roundCash(BigDecimal amount) {
        long cents = amount.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
        long sign = cents < 0 ? -1 : 1;
        long abs = Math.abs(cents);
        long rem = abs % 10;
        long rounded = rem <= 5 ? abs - rem : abs + (10 - rem);
        return BigDecimal.valueOf(sign * rounded, 2);
    }

    public static boolean isTaxInvoice(BigDecimal total) {
        return total.compareTo(TAX_INVOICE_THRESHOLD) > 0;
    }
}

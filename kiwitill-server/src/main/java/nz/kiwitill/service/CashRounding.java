package nz.kiwitill.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * NZ has no 1c, 2c or 5c coins, so cash totals are rounded to the nearest 10 cents
 * ("Swedish rounding"). Card/EFTPOS payments are charged to the exact cent.
 *
 * Endings of 1-4c round down, 6-9c round up. For an exact 5c the store chooses;
 * this till rounds DOWN, in the customer's favour (a common NZ retail policy).
 */
public final class CashRounding {

    private CashRounding() {
    }

    public static BigDecimal round(BigDecimal amount) {
        long cents = amount.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
        long sign = cents < 0 ? -1 : 1;
        long abs = Math.abs(cents);
        long remainder = abs % 10;
        long rounded = remainder <= 5 ? abs - remainder : abs + (10 - remainder);
        return BigDecimal.valueOf(sign * rounded, 2);
    }

    /** The rounding adjustment (rounded minus original), e.g. -0.03 or +0.02. */
    public static BigDecimal adjustment(BigDecimal amount) {
        return round(amount).subtract(amount.setScale(2, RoundingMode.HALF_UP));
    }
}

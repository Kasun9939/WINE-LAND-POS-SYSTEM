package nz.kiwitill.desktop.util;

import java.math.BigDecimal;

/**
 * Loyalty club rules, in one place so they're easy to change:
 * - a sale over $25 (the whole sale total) earns 2 points
 * - every 100 points turns into a $10 voucher automatically
 * - a single sale over $200 earns a $10 voucher straight away
 */
public final class Loyalty {

    public static final BigDecimal BONUS_OVER = new BigDecimal("25.00");   // sale total must be MORE than this
    public static final int POINTS_PER_SALE = 2;
    public static final int POINTS_FOR_VOUCHER = 100;
    public static final BigDecimal VOUCHER_VALUE = new BigDecimal("10.00");
    public static final BigDecimal BIG_SPEND_OVER = new BigDecimal("200.00"); // sale total must be MORE than this

    private Loyalty() {
    }

    /** Points for a whole sale: 2 points if the total is over $25, otherwise 0. */
    public static int pointsForSale(BigDecimal saleTotal) {
        return saleTotal.compareTo(BONUS_OVER) > 0 ? POINTS_PER_SALE : 0;
    }

    /** 1 voucher if the sale total is over $200, otherwise 0. */
    public static int bigSpendVouchers(BigDecimal saleTotal) {
        return saleTotal.compareTo(BIG_SPEND_OVER) > 0 ? 1 : 0;
    }
}
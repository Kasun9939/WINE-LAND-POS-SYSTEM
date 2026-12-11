package nz.kiwitill.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * New Zealand GST is 15%. Shelf prices include GST, so the GST inside a price is
 * 15/115 = 3/23 of it. Example: $115.00 includes $15.00 GST.
 */
public final class GstCalculator {

    public static final BigDecimal GST_RATE = new BigDecimal("0.15");
    /** Above this GST-inclusive amount a receipt must carry full taxable supply information. */
    public static final BigDecimal TAX_INVOICE_THRESHOLD = new BigDecimal("200.00");
    /** Above this amount a tax invoice also needs the buyer's name and an identifier. */
    public static final BigDecimal BUYER_DETAILS_THRESHOLD = new BigDecimal("1000.00");

    private static final BigDecimal THREE = BigDecimal.valueOf(3);
    private static final BigDecimal TWENTY_THREE = BigDecimal.valueOf(23);

    private GstCalculator() {
    }

    /** GST contained in a GST-inclusive amount, rounded to the cent. */
    public static BigDecimal gstFromInclusive(BigDecimal inclusive) {
        return inclusive.multiply(THREE).divide(TWENTY_THREE, 2, RoundingMode.HALF_UP);
    }

    /** The GST-exclusive part of a GST-inclusive amount. */
    public static BigDecimal exclusiveFromInclusive(BigDecimal inclusive) {
        return inclusive.subtract(gstFromInclusive(inclusive)).setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean needsTaxInvoice(BigDecimal inclusive) {
        return inclusive.compareTo(TAX_INVOICE_THRESHOLD) > 0;
    }
}

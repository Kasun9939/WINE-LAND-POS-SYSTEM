package nz.kiwitill.desktop.util;

import nz.kiwitill.desktop.model.Models.EndOfDay;
import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.model.Models.ReceiptLine;

import java.math.BigDecimal;

/** Lays out a receipt / tax invoice and the end-of-day report as fixed-width text for a receipt printer. */
public final class ReceiptFormatter {

    public static final int WIDTH = 40;

    private ReceiptFormatter() {
    }

    public static String receipt(Receipt r) {
        StringBuilder b = new StringBuilder();
        if (r.store() != null) {
            center(b, r.store().name());
            center(b, r.store().address());
            center(b, "GST No. " + r.store().gstNumber());
        }
        b.append('\n');
        center(b, r.isRefund() ? "*** REFUND ***" : r.taxInvoice() ? "TAX INVOICE" : "RECEIPT");
        b.append('\n');
        row(b, r.receiptNo(), displayTime(r.createdAt()));
        if (r.isRefund()) {
            b.append("For receipt ").append(r.originalReceiptNo()).append('\n');
            b.append("Reason: ").append(r.refundReason()).append('\n');
        }
        rule(b);
        for (ReceiptLine l : r.lines()) {
            b.append(cut(l.name(), WIDTH)).append('\n');
            row(b, "  " + l.qty() + " x " + Money.fmt(l.unitPrice()), Money.fmt(l.lineTotal()));
        }
        rule(b);
        if (nonZero(r.memberSavings())) row(b, "Member savings", Money.fmt(r.memberSavings()));
        row(b, "TOTAL incl GST", Money.fmt(r.total()));
        row(b, "GST 15% included", Money.fmt(r.gst()));
        if (r.taxInvoice()) row(b, "Total excl GST", Money.fmt(r.exclGst()));
        if (nonZero(r.rounding())) row(b, "Cash rounding", Money.signed(r.rounding()));
        rule(b);
        row(b, (r.isRefund() ? "Refunded " : "Paid ") + r.paymentMethod(), Money.fmt(r.amountPaid()));
        if (r.tendered() != null) {
            row(b, "Cash received", Money.fmt(r.tendered()));
            row(b, "Change", Money.fmt(r.change()));
        }
        if (r.authCode() != null) row(b, "EFTPOS approved", "Auth " + r.authCode());
        if (r.buyerName() != null) {
            rule(b);
            b.append("Buyer: ").append(r.buyerName()).append('\n');
            if (r.buyerIdentifier() != null) b.append(r.buyerIdentifier()).append('\n');
        }
        if (r.memberName() != null) {
            rule(b);
            b.append("Member: ").append(r.memberName()).append('\n');
            row(b, r.pointsEarned() >= 0 ? "Points earned" : "Points reversed", String.valueOf(Math.abs(r.pointsEarned())));
            if (r.memberPoints() != null) row(b, "Points balance", String.valueOf(r.memberPoints()));
        }
        if (r.ageVerified()) b.append("R18 ID checked\n");
        rule(b);
        center(b, "Thank you - Kia ora");
        return b.toString();
    }

    public static String endOfDay(EndOfDay e, String storeName, BigDecimal counted) {
        StringBuilder b = new StringBuilder();
        center(b, storeName == null ? "Wine Land" : storeName);
        center(b, "END OF DAY (Z) REPORT");
        center(b, e.date());
        rule(b);
        row(b, "Sales", String.valueOf(e.saleCount()));
        row(b, "Items sold", String.valueOf(e.itemsSold()));
        row(b, "Gross sales", Money.fmt(e.grossSales()));
        row(b, "Refunds (" + e.refundCount() + ")", "-" + Money.fmt(e.refunds()));
        row(b, "NET SALES", Money.fmt(e.netSales()));
        row(b, "GST collected", Money.fmt(e.gstCollected()));
        row(b, "Member savings", Money.fmt(e.memberSavings()));
        rule(b);
        row(b, "EFTPOS", Money.fmt(e.eftposTotal()));
        row(b, "Cash rounding", Money.signed(e.roundingTotal()));
        rule(b);
        row(b, "Opening float", Money.fmt(e.cashFloat()));
        row(b, "Cash sales", Money.fmt(e.cashSales()));
        row(b, "Cash refunds", "-" + Money.fmt(e.cashRefunds()));
        row(b, "EXPECTED IN DRAWER", Money.fmt(e.expectedCash()));
        if (counted != null) {
            row(b, "Counted", Money.fmt(counted));
            row(b, "Over / (short)", Money.signed(counted.subtract(e.expectedCash())));
        }
        return b.toString();
    }

    /** "2026-12-10T14:05:33" -> "10/12/2026 14:05" */
    public static String displayTime(String iso) {
        if (iso == null || iso.length() < 16) return iso == null ? "" : iso;
        return iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) + " " + iso.substring(11, 16);
    }

    private static boolean nonZero(BigDecimal v) {
        return v != null && v.signum() != 0;
    }

    private static void rule(StringBuilder b) {
        b.append("-".repeat(WIDTH)).append('\n');
    }

    private static void center(StringBuilder b, String s) {
        String t = cut(s == null ? "" : s, WIDTH);
        b.append(" ".repeat((WIDTH - t.length()) / 2)).append(t).append('\n');
    }

    private static void row(StringBuilder b, String left, String right) {
        String r = right == null ? "" : right;
        String l = cut(left, WIDTH - r.length() - 1);
        b.append(l).append(" ".repeat(WIDTH - l.length() - r.length())).append(r).append('\n');
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + ".";
    }
}

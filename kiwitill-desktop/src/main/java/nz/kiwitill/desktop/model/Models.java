package nz.kiwitill.desktop.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Data the desktop till works with. The shapes match the Spring Boot server's JSON exactly,
 * so the same records are used for the server and for the offline demo.
 */
public final class Models {

    private Models() {
    }

    public record StoreInfo(String name, String gstNumber, String address) {
    }

    public record Product(long id, String barcode, String name, String category, BigDecimal price,
                          BigDecimal memberPrice, int stockQty, int reorderLevel, boolean r18, boolean lowStock) {
    }

    /** Loyalty member: points build up to $10 vouchers (see util/Loyalty). */
    public record Member(long id, String name, String phone, String email, int points, int vouchers) {
    }

    public record CartLine(long productId, int qty) {
    }

    public record QuoteLine(long productId, String name, int qty, BigDecimal unitPrice,
                            BigDecimal lineTotal, boolean r18) {
    }

    public record Quote(List<QuoteLine> lines, BigDecimal total, BigDecimal gst, BigDecimal exclGst,
                        BigDecimal memberSavings, BigDecimal rounding, BigDecimal amountDue,
                        boolean containsR18, boolean taxInvoice) {
    }

    public record CheckoutRequest(List<CartLine> lines, Long memberId, String paymentMethod,
                                  BigDecimal cashTendered, boolean ageVerified, boolean simulateDecline,
                                  String buyerName, String buyerIdentifier) {
    }

    public record ReceiptLine(long productId, String name, int qty, BigDecimal unitPrice,
                              BigDecimal lineTotal, boolean r18, int refundedQty) {
    }

    public record Receipt(String receiptNo, String type, String createdAt, String paymentMethod,
                          List<ReceiptLine> lines, BigDecimal total, BigDecimal gst, BigDecimal exclGst,
                          BigDecimal memberSavings, BigDecimal rounding, BigDecimal amountPaid,
                          BigDecimal tendered, BigDecimal change, String authCode, boolean ageVerified,
                          String memberName, int pointsEarned, Integer memberPoints, boolean taxInvoice,
                          String buyerName, String buyerIdentifier, String originalReceiptNo,
                          String refundReason, StoreInfo store) {

        public boolean isRefund() {
            return "REFUND".equals(type);
        }
    }

    public record EndOfDay(String date, int saleCount, int refundCount, int itemsSold, BigDecimal grossSales,
                           BigDecimal refunds, BigDecimal netSales, BigDecimal gstCollected,
                           BigDecimal eftposTotal, BigDecimal cashSales, BigDecimal cashRefunds,
                           BigDecimal cashFloat, BigDecimal expectedCash, BigDecimal roundingTotal,
                           BigDecimal memberSavings) {
    }

    /** A staff member who can log in to the till. */
    public record Staff(String name, String role, String pin) {

        /** Any role with "manager" in it (Manager, Store Manager, Duty Manager) gets manager rights. */
        public boolean isManager() {
            return role.toLowerCase().contains("manager");
        }

        @Override
        public String toString() {
            return name + " (" + role + ")";   // shows the role exactly as written
        }
    }
}
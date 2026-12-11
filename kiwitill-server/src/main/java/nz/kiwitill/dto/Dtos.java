package nz.kiwitill.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import nz.kiwitill.model.PaymentMethod;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request and response shapes for the REST API (Java records = immutable DTOs).
 * Kept in one file so the whole API contract is easy to read.
 */
public final class Dtos {

    private Dtos() {
    }

    // ---------- requests ----------

    public record CartLine(@NotNull Long productId, @Min(1) int qty) {
    }

    public record QuoteRequest(
            @NotEmpty List<@Valid CartLine> lines,
            Long memberId,
            PaymentMethod paymentMethod) {
    }

    public record CheckoutRequest(
            @NotEmpty List<@Valid CartLine> lines,
            Long memberId,
            @NotNull PaymentMethod paymentMethod,
            BigDecimal cashTendered,
            boolean ageVerified,
            boolean simulateDecline,
            String buyerName,
            String buyerIdentifier) {
    }

    public record RefundRequest(
            @NotEmpty List<@Valid CartLine> lines,
            @NotBlank String managerPin,
            String reason) {
    }

    public record StockAdjustment(@NotNull Integer delta, @NotBlank String reason) {
    }

    public record NewMember(
            @NotBlank String name,
            @NotBlank @Pattern(regexp = "0\\d{7,10}", message = "use an NZ phone number, e.g. 0211234567") String phone,
            @Email String email) {
    }

    // ---------- responses ----------

    public record StoreInfo(String name, String gstNumber, String address) {
    }

    public record QuoteLine(Long productId, String name, int qty, BigDecimal unitPrice,
                            BigDecimal lineTotal, boolean r18) {
    }

    public record Quote(
            List<QuoteLine> lines,
            BigDecimal total,
            BigDecimal gst,
            BigDecimal exclGst,
            BigDecimal memberSavings,
            BigDecimal rounding,
            BigDecimal amountDue,
            boolean containsR18,
            boolean taxInvoice) {
    }

    public record ReceiptLine(Long productId, String name, int qty, BigDecimal unitPrice,
                              BigDecimal lineTotal, boolean r18, int refundedQty) {
    }

    public record Receipt(
            String receiptNo,
            String type,
            String createdAt,
            String paymentMethod,
            List<ReceiptLine> lines,
            BigDecimal total,
            BigDecimal gst,
            BigDecimal exclGst,
            BigDecimal memberSavings,
            BigDecimal rounding,
            BigDecimal amountPaid,
            BigDecimal tendered,
            BigDecimal change,
            String authCode,
            boolean ageVerified,
            String memberName,
            int pointsEarned,
            Integer memberPoints,
            boolean taxInvoice,
            String buyerName,
            String buyerIdentifier,
            String originalReceiptNo,
            String refundReason,
            StoreInfo store) {
    }

    public record EndOfDayReport(
            String date,
            int saleCount,
            int refundCount,
            int itemsSold,
            BigDecimal grossSales,
            BigDecimal refunds,
            BigDecimal netSales,
            BigDecimal gstCollected,
            BigDecimal eftposTotal,
            BigDecimal cashSales,
            BigDecimal cashRefunds,
            BigDecimal cashFloat,
            BigDecimal expectedCash,
            BigDecimal roundingTotal,
            BigDecimal memberSavings) {
    }
}

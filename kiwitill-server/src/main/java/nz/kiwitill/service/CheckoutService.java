package nz.kiwitill.service;

import nz.kiwitill.config.StoreSettings;
import nz.kiwitill.dto.Dtos.CartLine;
import nz.kiwitill.dto.Dtos.CheckoutRequest;
import nz.kiwitill.dto.Dtos.Quote;
import nz.kiwitill.dto.Dtos.QuoteLine;
import nz.kiwitill.dto.Dtos.QuoteRequest;
import nz.kiwitill.dto.Dtos.Receipt;
import nz.kiwitill.dto.Dtos.ReceiptLine;
import nz.kiwitill.dto.Dtos.RefundRequest;
import nz.kiwitill.dto.Dtos.StoreInfo;
import nz.kiwitill.model.Member;
import nz.kiwitill.model.PaymentMethod;
import nz.kiwitill.model.Product;
import nz.kiwitill.model.Sale;
import nz.kiwitill.model.SaleLine;
import nz.kiwitill.model.SaleType;
import nz.kiwitill.repo.MemberRepository;
import nz.kiwitill.repo.ProductRepository;
import nz.kiwitill.repo.SaleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The heart of the till: pricing a cart, taking payment, and refunds.
 */
@Service
@Transactional
public class CheckoutService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final ProductRepository products;
    private final MemberRepository members;
    private final SaleRepository sales;
    private final MockEftposTerminal terminal;
    private final StoreSettings settings;
    private final Clock clock;

    public CheckoutService(ProductRepository products, MemberRepository members, SaleRepository sales,
                           MockEftposTerminal terminal, StoreSettings settings, Clock clock) {
        this.products = products;
        this.members = members;
        this.sales = sales;
        this.terminal = terminal;
        this.settings = settings;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ quote

    /** Price the cart without saving anything: the till calls this on every change. */
    @Transactional(readOnly = true)
    public Quote quote(QuoteRequest request) {
        return price(request.lines(), request.memberId(), request.paymentMethod());
    }

    private Quote price(List<CartLine> cart, Long memberId, PaymentMethod method) {
        boolean isMember = memberId != null;

        List<QuoteLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal savings = BigDecimal.ZERO;
        boolean containsR18 = false;

        for (Map.Entry<Long, Integer> e : merge(cart).entrySet()) {
            Product p = findProduct(e.getKey());
            int qty = e.getValue();
            BigDecimal unit = p.priceFor(isMember);
            BigDecimal lineTotal = unit.multiply(BigDecimal.valueOf(qty));

            lines.add(new QuoteLine(p.getId(), p.getName(), qty, unit, lineTotal, p.isR18()));
            total = total.add(lineTotal);
            savings = savings.add(p.getPrice().subtract(unit).multiply(BigDecimal.valueOf(qty)));
            containsR18 |= p.isR18();
        }

        total = total.setScale(2, RoundingMode.HALF_UP);
        BigDecimal gst = GstCalculator.gstFromInclusive(total);
        BigDecimal rounding = method == PaymentMethod.CASH
                ? CashRounding.adjustment(total)
                : BigDecimal.ZERO.setScale(2,RoundingMode.HALF_UP);

        return new Quote(lines, total, gst, total.subtract(gst), savings.setScale(2, RoundingMode.HALF_UP),
                rounding, total.add(rounding), containsR18, GstCalculator.needsTaxInvoice(total));
    }

    // --------------------------------------------------------------- checkout

    public Receipt checkout(CheckoutRequest req) {
        Quote quote = price(req.lines(), req.memberId(), req.paymentMethod());

        // 1. Sale and Supply of Alcohol: R18 items need a confirmed ID check
        if (quote.containsR18() && !req.ageVerified()) {
            throw PosException.badRequest(
                    "ID check needed: this sale has R18 items. Confirm the customer is 18 or over.");
        }

        // 2. Stock check before taking any money
        for (QuoteLine line : quote.lines()) {
            Product p = findProduct(line.productId());
            if (p.getStockQty() < line.qty()) {
                throw PosException.badRequest(
                        "Not enough stock for " + p.getName() + " (" + p.getStockQty() + " left)");
            }
        }

        Sale sale = new Sale(SaleType.SALE, req.paymentMethod(), LocalDateTime.now(clock));

        // 3. Payment
        if (req.paymentMethod() == PaymentMethod.CASH) {
            BigDecimal tendered = req.cashTendered();
            if (tendered == null || tendered.compareTo(quote.amountDue()) < 0) {
                throw PosException.badRequest("Cash tendered must be at least $" + quote.amountDue());
            }
            sale.setTendered(tendered.setScale(2, RoundingMode.HALF_UP));
            sale.setChangeGiven(tendered.subtract(quote.amountDue()).setScale(2, RoundingMode.HALF_UP));
        } else {
            MockEftposTerminal.PaymentResult result = terminal.charge(quote.amountDue(), req.simulateDecline());
            if (!result.approved()) {
                throw new PosException(HttpStatus.PAYMENT_REQUIRED, result.message());
            }
            sale.setAuthCode(result.authCode());
        }

        // 4. Lines + stock movement
        for (QuoteLine line : quote.lines()) {
            sale.addLine(new SaleLine(line.productId(), line.name(), line.qty(), line.unitPrice(), line.r18()));
            Product p = findProduct(line.productId());
            p.setStockQty(p.getStockQty() - line.qty());
        }

        // 5. Totals
        sale.setTotal(quote.total());
        sale.setGst(quote.gst());
        sale.setMemberSavings(quote.memberSavings());
        sale.setRounding(quote.rounding());
        sale.setAmountPaid(quote.amountDue());
        sale.setAgeVerified(req.ageVerified());
        sale.setBuyerName(blankToNull(req.buyerName()));
        sale.setBuyerIdentifier(blankToNull(req.buyerIdentifier()));

        // 6. Loyalty: 2 points for a sale over $25, $10 voucher for a sale over $200
        if (req.memberId() != null) {
            Member m = findMember(req.memberId());
            int points = LoyaltyRules.pointsForSale(quote.total());
            m.addPoints(points);                                         // 100 points -> $10 voucher
            m.addVouchers(LoyaltyRules.bigSpendVouchers(quote.total())); // over $200 -> $10 voucher
            sale.setMember(m);
            sale.setPointsEarned(points);
        }

        sales.save(sale);
        sale.setReceiptNo(String.format("KT-%06d", sale.getId()));
        return toReceipt(sale);
    }

    // ----------------------------------------------------------------- refund

    public Receipt refund(String receiptNo, RefundRequest req) {
        if (!settings.managerPin().equals(req.managerPin())) {
            throw new PosException(HttpStatus.FORBIDDEN, "Manager PIN is incorrect");
        }
        Sale original = sales.findByReceiptNo(receiptNo)
                .orElseThrow(() -> PosException.notFound("No receipt " + receiptNo));
        if (original.getType() != SaleType.SALE) {
            throw PosException.badRequest("Only sale receipts can be refunded");
        }

        Sale refund = new Sale(SaleType.REFUND, original.getPaymentMethod(), LocalDateTime.now(clock));
        BigDecimal total = BigDecimal.ZERO;

        // how much of the original sale the customer still keeps (before this refund)
        BigDecimal alreadyRefunded = original.getLines().stream()
                .map(l -> l.getUnitPrice().multiply(BigDecimal.valueOf(l.getRefundedQty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal keptBefore = original.getTotal().subtract(alreadyRefunded);

        for (Map.Entry<Long, Integer> e : merge(req.lines()).entrySet()) {
            SaleLine sold = original.getLines().stream()
                    .filter(l -> l.getProductId().equals(e.getKey()))
                    .findFirst()
                    .orElseThrow(() -> PosException.badRequest("That item is not on receipt " + receiptNo));
            int qty = e.getValue();
            if (qty > sold.refundableQty()) {
                throw PosException.badRequest("Only " + sold.refundableQty() + " x "
                        + sold.getProductName() + " can still be refunded");
            }
            sold.setRefundedQty(sold.getRefundedQty() + qty);
            refund.addLine(new SaleLine(sold.getProductId(), sold.getProductName(), qty,
                    sold.getUnitPrice(), sold.isR18()));
            total = total.add(sold.getUnitPrice().multiply(BigDecimal.valueOf(qty)));

            // put the stock back on the shelf
            products.findById(sold.getProductId()).ifPresent(p -> p.setStockQty(p.getStockQty() + qty));
        }

        total = total.setScale(2, RoundingMode.HALF_UP);
        BigDecimal rounding = original.getPaymentMethod() == PaymentMethod.CASH
                ? CashRounding.adjustment(total)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        refund.setTotal(total);
        refund.setGst(GstCalculator.gstFromInclusive(total));
        refund.setRounding(rounding);
        refund.setAmountPaid(total.add(rounding));
        refund.setOriginalReceiptNo(receiptNo);
        refund.setRefundReason(req.reason() == null || req.reason().isBlank() ? "Customer return" : req.reason());

        if (original.getMember() != null) {
            Member m = original.getMember();
            BigDecimal keptAfter = keptBefore.subtract(total);
            // take the 2 points back only if the refund brings the sale to $25 or less
            int points = LoyaltyRules.pointsForSale(keptBefore) - LoyaltyRules.pointsForSale(keptAfter);
            // take the $10 voucher back only if the refund brings the sale to $200 or less
            int vouchers = LoyaltyRules.bigSpendVouchers(keptBefore) - LoyaltyRules.bigSpendVouchers(keptAfter);
            m.addPoints(-points);
            m.addVouchers(-vouchers);
            refund.setMember(m);
            refund.setPointsEarned(-points);
        }

        sales.save(refund);
        refund.setReceiptNo(String.format("RF-%06d", refund.getId()));
        return toReceipt(refund);
    }

    // ----------------------------------------------------------------- lookups

    @Transactional(readOnly = true)
    public Receipt findReceipt(String receiptNo) {
        return sales.findByReceiptNo(receiptNo)
                .map(this::toReceipt)
                .orElseThrow(() -> PosException.notFound("No receipt " + receiptNo));
    }

    @Transactional(readOnly = true)
    public List<Receipt> recent(int limit) {
        return sales.findAllByOrderByCreatedAtDesc(PageRequest.of(0, Math.clamp(limit, 1, 50)))
                .stream().map(this::toReceipt).toList();
    }

    // ----------------------------------------------------------------- helpers

    private Receipt toReceipt(Sale s) {
        List<ReceiptLine> lines = s.getLines().stream()
                .map(l -> new ReceiptLine(l.getProductId(), l.getProductName(), l.getQty(),
                        l.getUnitPrice(), l.getLineTotal(), l.isR18(), l.getRefundedQty()))
                .toList();
        Member m = s.getMember();
        return new Receipt(
                s.getReceiptNo(), s.getType().name(), s.getCreatedAt().format(TS), s.getPaymentMethod().name(),
                lines, s.getTotal(), s.getGst(), s.getTotal().subtract(s.getGst()), s.getMemberSavings(),
                s.getRounding(), s.getAmountPaid(), s.getTendered(), s.getChangeGiven(), s.getAuthCode(),
                s.isAgeVerified(), m == null ? null : m.getName(), s.getPointsEarned(),
                m == null ? null : m.getPoints(), GstCalculator.needsTaxInvoice(s.getTotal()),
                s.getBuyerName(), s.getBuyerIdentifier(), s.getOriginalReceiptNo(), s.getRefundReason(),
                new StoreInfo(settings.storeName(), settings.gstNumber(), settings.address()));
    }

    /** Same product scanned twice = one line with qty 2. */
    private Map<Long, Integer> merge(List<CartLine> cart) {
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (CartLine line : cart) {
            merged.merge(line.productId(), line.qty(), Integer::sum);
        }
        return merged;
    }

    private Product findProduct(Long id) {
        return products.findById(id).orElseThrow(() -> PosException.notFound("No product with id " + id));
    }

    private Member findMember(Long id) {
        return members.findById(id).orElseThrow(() -> PosException.notFound("No member with id " + id));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

package nz.kiwitill.desktop.backend;

import nz.kiwitill.desktop.model.Models.CartLine;
import nz.kiwitill.desktop.model.Models.CheckoutRequest;
import nz.kiwitill.desktop.model.Models.EndOfDay;
import nz.kiwitill.desktop.model.Models.Member;
import nz.kiwitill.desktop.model.Models.Product;
import nz.kiwitill.desktop.model.Models.Quote;
import nz.kiwitill.desktop.model.Models.QuoteLine;
import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.model.Models.ReceiptLine;
import nz.kiwitill.desktop.model.Models.StoreInfo;
import nz.kiwitill.desktop.util.Loyalty;
import nz.kiwitill.desktop.util.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Offline demo: sample products and members kept in memory, with the same rules as the server
 * (R18 ID check, GST, cash rounding, stock, manager PIN refunds). Nothing is saved when you close the app.
 */
public class DemoBackend implements PosBackend {

    private static final String PIN = "1234";
    private static final BigDecimal FLOAT = new BigDecimal("200.00");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final StoreInfo store = new StoreInfo("Wine Land Liquor (demo store)", "123-456-789",
            "59 Spring St,Onehunga, Auckland 1061");

    /** Mutable product row inside the demo "database". */
    private static final class P {
        long id; String barcode, name, category; BigDecimal price, member; int stock, reorder; boolean r18;
    }

    private static final class M {
        long id; String name, phone, email; int points, vouchers;
    }

    private static final class S {
        String receiptNo, type, method, buyerName, buyerId, originalNo, reason, authCode;
        LocalDateTime createdAt;
        final List<ReceiptLine> lines = new ArrayList<>();
        final Map<Long, Integer> refunded = new LinkedHashMap<>();
        BigDecimal total, gst, savings = Money.ZERO, rounding = Money.ZERO, paid, tendered, change;
        BigDecimal refundedTotal = Money.ZERO;   // how much of this sale has been refunded so far
        boolean ageVerified;
        Long memberId;
        int points;
    }

    private final List<P> products = new ArrayList<>();
    private final List<M> members = new ArrayList<>();
    private final List<S> sales = new ArrayList<>();
    private int nextReceipt = 1;

    public DemoBackend() {
        p("9421000000011", "Harbour Lager 12 x 330ml", "Beer", "26.99", "23.99", 40, 10, true);
        p("9421000000028", "Pacific Pale Ale 6 x 330ml", "Beer", "19.99", null, 24, 8, true);
        p("9421000000035", "Hazy IPA 4 x 440ml", "Beer", "22.49", "19.99", 6, 8, true);
        p("9421000000042", "Marlborough Sauvignon Blanc 750ml", "Wine", "15.99", "12.99", 36, 12, true);
        p("9421000000059", "Central Otago Pinot Noir 750ml", "Wine", "29.99", "26.99", 18, 6, true);
        p("9421000000066", "Hawk's Bay Rose 750ml", "Wine", "17.49", null, 4, 6, true);
        p("9421000000073", "Classic Vodka 1L", "Spirits", "54.99", "49.99", 12, 4, true);
        p("9421000000080", "London Dry Gin 700ml", "Spirits", "62.99", null, 9, 4, true);
        p("9421000000097", "Single Malt Whisky 700ml", "Spirits", "89.99", "84.99", 5, 3, true);
        p("9421000000103", "Bourbon & Cola 10 x 250ml", "RTD", "28.99", "25.99", 30, 10, true);
        p("9421000000110", "Vodka Lime Soda 10 x 330ml", "RTD", "27.49", null, 22, 10, true);
        p("9421000000127", "Salted Potato Chips 150g", "Snacks", "3.49", null, 60, 15, false);
        p("9421000000134", "Roasted Peanuts 200g", "Snacks", "4.29", null, 35, 10, false);
        p("9421000000141", "Sparkling Water 1.25L", "Mixers", "2.39", null, 48, 12, false);
        p("9421000000158", "Tonic Water 4 x 300ml", "Mixers", "6.99", null, 20, 6, false);
        p("9421000000165", "Ice Bag 5kg", "Ice", "6.50", null, 25, 10, false);
        m("Aroha Nata", "0211234567", "aroha@example.com", 96);
        m("James Wilson", "0279876543", "james@example.com", 45);

        // a few sales from earlier today, so Reporting and End of Day have data
        LocalDateTime start = LocalDate.now().atStartOfDay();
        long secondsSoFar = java.time.Duration.between(start, LocalDateTime.now()).getSeconds();
        doCheckout(new CheckoutRequest(List.of(new CartLine(1, 1), new CartLine(16, 1)), null, "CASH",
                new BigDecimal("50"), true, false, null, null), start.plusSeconds(secondsSoFar * 3 / 10));
        doCheckout(new CheckoutRequest(List.of(new CartLine(4, 2), new CartLine(12, 2)), 1L, "EFTPOS",
                null, true, false, null, null), start.plusSeconds(secondsSoFar * 55 / 100));
        doCheckout(new CheckoutRequest(List.of(new CartLine(9, 1), new CartLine(15, 1)), null, "EFTPOS",
                null, true, false, null, null), start.plusSeconds(secondsSoFar * 8 / 10));
    }

    private void p(String barcode, String name, String cat, String price, String member, int stock, int reorder, boolean r18) {
        P p = new P();
        p.id = products.size() + 1; p.barcode = barcode; p.name = name; p.category = cat;
        p.price = new BigDecimal(price); p.member = member == null ? null : new BigDecimal(member);
        p.stock = stock; p.reorder = reorder; p.r18 = r18;
        products.add(p);
    }

    private void m(String name, String phone, String email, int points) {
        M m = new M();
        m.id = members.size() + 1; m.name = name; m.phone = phone; m.email = email; m.points = points;
        members.add(m);
    }

    @Override
    public String describe() {
        return "Demo mode (offline sample data)";
    }

    // ---------------------------------------------------------------- lookups

    private P findP(long id) {
        return products.stream().filter(p -> p.id == id).findFirst()
                .orElseThrow(() -> new BackendException("No product with id " + id));
    }

    private M findM(long id) {
        return members.stream().filter(m -> m.id == id).findFirst()
                .orElseThrow(() -> new BackendException("No member with id " + id));
    }

    private static Product json(P p) {
        return new Product(p.id, p.barcode, p.name, p.category, p.price, p.member, p.stock, p.reorder, p.r18,
                p.stock <= p.reorder);
    }

    private static Member json(M m) {
        return new Member(m.id, m.name, m.phone, m.email, m.points, m.vouchers);
    }

    @Override
    public StoreInfo store() {
        return store;
    }

    @Override
    public List<Product> products(String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return products.stream()
                .filter(p -> q.isEmpty() || p.name.toLowerCase().contains(q) || p.barcode.startsWith(q)
                        || p.category.equalsIgnoreCase(q))
                .sorted(Comparator.comparing((P p) -> p.category).thenComparing(p -> p.name))
                .map(DemoBackend::json).toList();
    }

    @Override
    public Product byBarcode(String barcode) {
        return products.stream().filter(p -> p.barcode.equals(barcode)).findFirst().map(DemoBackend::json)
                .orElseThrow(() -> new BackendException("No product with barcode " + barcode));
    }

    @Override
    public Product adjustStock(long productId, int delta, String reason) {
        P p = findP(productId);
        if (p.stock + delta < 0) throw new BackendException("Stock can't go below zero (" + p.stock + " on hand)");
        p.stock += delta;
        return json(p);
    }

    // ------------------------------------------------------------------ sales

    private static Map<Long, Integer> merge(List<CartLine> lines) {
        Map<Long, Integer> m = new LinkedHashMap<>();
        for (CartLine l : lines) m.merge(l.productId(), l.qty(), Integer::sum);
        return m;
    }

    @Override
    public Quote quote(List<CartLine> lines, Long memberId, String method) {
        if (lines == null || lines.isEmpty()) throw new BackendException("lines: must not be empty");
        boolean isMember = memberId != null;
        if (isMember) findM(memberId);   // stops with "No member with id ..." if it doesn't exist
        List<QuoteLine> out = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO, savings = BigDecimal.ZERO;
        boolean r18 = false;
        for (Map.Entry<Long, Integer> e : merge(lines).entrySet()) {
            P p = findP(e.getKey());
            int qty = e.getValue();
            BigDecimal unit = isMember && p.member != null ? p.member : p.price;
            BigDecimal lt = unit.multiply(BigDecimal.valueOf(qty));
            out.add(new QuoteLine(p.id, p.name, qty, unit, lt, p.r18));
            total = total.add(lt);
            savings = savings.add(p.price.subtract(unit).multiply(BigDecimal.valueOf(qty)));
            r18 |= p.r18;
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        BigDecimal gst = Money.gstFromInclusive(total);
        BigDecimal rounding = "CASH".equals(method) ? Money.roundCash(total).subtract(total) : Money.ZERO;
        return new Quote(out, total, gst, total.subtract(gst), savings.setScale(2, RoundingMode.HALF_UP), rounding, total.add(rounding),
                r18, Money.isTaxInvoice(total));
    }

    @Override
    public Receipt checkout(CheckoutRequest r) {
        return receipt(doCheckout(r, LocalDateTime.now()));
    }

    private S doCheckout(CheckoutRequest r, LocalDateTime at) {
        Quote q = quote(r.lines(), r.memberId(), r.paymentMethod());
        if (q.containsR18() && !r.ageVerified()) {
            throw new BackendException("ID check needed: this sale has R18 items. Confirm the customer is 18 or over.");
        }
        for (QuoteLine l : q.lines()) {
            P p = findP(l.productId());
            if (p.stock < l.qty()) throw new BackendException("Not enough stock for " + p.name + " (" + p.stock + " left)");
        }
        S s = new S();
        s.type = "SALE"; s.method = r.paymentMethod(); s.createdAt = at;
        if ("CASH".equals(r.paymentMethod())) {
            if (r.cashTendered() == null || r.cashTendered().compareTo(q.amountDue()) < 0) {
                throw new BackendException("Cash tendered must be at least " + Money.fmt(q.amountDue()));
            }
            s.tendered = r.cashTendered().setScale(2, RoundingMode.HALF_UP);
            s.change = s.tendered.subtract(q.amountDue());
        } else {
            if (r.simulateDecline()) throw new BackendException("DECLINED - insufficient funds (simulated)");
            s.authCode = String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
        }
        for (QuoteLine l : q.lines()) {
            s.lines.add(new ReceiptLine(l.productId(), l.name(), l.qty(), l.unitPrice(), l.lineTotal(), l.r18(), 0));
            findP(l.productId()).stock -= l.qty();
        }
        s.total = q.total(); s.gst = q.gst(); s.savings = q.memberSavings(); s.rounding = q.rounding();
        s.paid = q.amountDue(); s.ageVerified = r.ageVerified();
        s.buyerName = blank(r.buyerName()); s.buyerId = blank(r.buyerIdentifier());
        if (r.memberId() != null) {
            M m = findM(r.memberId());
            s.memberId = m.id;
            // 2 points when the sale total is over $25
            s.points = Loyalty.pointsForSale(q.total());
            m.points += s.points;
            // every 100 points turns into a $10 voucher
            while (m.points >= Loyalty.POINTS_FOR_VOUCHER) {
                m.points -= Loyalty.POINTS_FOR_VOUCHER;
                m.vouchers++;
            }
            // a sale over $200 earns a $10 voucher straight away
            m.vouchers += Loyalty.bigSpendVouchers(q.total());
        }
        s.receiptNo = String.format("KT-%06d", nextReceipt++);
        sales.add(s);
        return s;
    }

    @Override
    public Receipt refund(String receiptNo, List<CartLine> lines, String managerPin, String reason) {
        if (!PIN.equals(managerPin)) throw new BackendException("Manager PIN is incorrect");
        S orig = sales.stream().filter(x -> x.receiptNo.equals(receiptNo)).findFirst()
                .orElseThrow(() -> new BackendException("No receipt " + receiptNo));
        if (!"SALE".equals(orig.type)) throw new BackendException("Only sale receipts can be refunded");
        Map<Long, Integer> wanted = merge(lines);
        for (Map.Entry<Long, Integer> e : wanted.entrySet()) {
            ReceiptLine sold = orig.lines.stream().filter(l -> l.productId() == e.getKey()).findFirst()
                    .orElseThrow(() -> new BackendException("That item is not on receipt " + receiptNo));
            int left = sold.qty() - orig.refunded.getOrDefault(sold.productId(), 0);
            if (e.getValue() > left) throw new BackendException("Only " + left + " x " + sold.name() + " can still be refunded");
        }
        S r = new S();
        r.type = "REFUND"; r.method = orig.method; r.createdAt = LocalDateTime.now();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> e : wanted.entrySet()) {
            ReceiptLine sold = orig.lines.stream().filter(l -> l.productId() == e.getKey()).findFirst().orElseThrow();
            int qty = e.getValue();
            orig.refunded.merge(sold.productId(), qty, Integer::sum);
            BigDecimal lt = sold.unitPrice().multiply(BigDecimal.valueOf(qty));
            r.lines.add(new ReceiptLine(sold.productId(), sold.name(), qty, sold.unitPrice(), lt, sold.r18(), 0));
            total = total.add(lt);
            findP(sold.productId()).stock += qty;
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        r.total = total; r.gst = Money.gstFromInclusive(total);
        r.rounding = "CASH".equals(orig.method) ? Money.roundCash(total).subtract(total) : Money.ZERO;
        r.paid = total.add(r.rounding);
        r.originalNo = receiptNo;
        r.reason = reason == null || reason.isBlank() ? "Customer return" : reason;
        if (orig.memberId != null) {
            M m = findM(orig.memberId);
            // take the 2 points back only when the refund brings the sale to $25 or less
            BigDecimal keptBefore = orig.total.subtract(orig.refundedTotal);
            BigDecimal keptAfter = keptBefore.subtract(total);
            int pts = Loyalty.pointsForSale(keptBefore) - Loyalty.pointsForSale(keptAfter);
            m.points = Math.max(0, m.points - pts);
            // take the $10 voucher back only when the refund brings the sale to $200 or less
            int v = Loyalty.bigSpendVouchers(keptBefore) - Loyalty.bigSpendVouchers(keptAfter);
            m.vouchers = Math.max(0, m.vouchers - v);
            r.memberId = m.id; r.points = -pts;
        }
        orig.refundedTotal = orig.refundedTotal.add(total);
        r.receiptNo = String.format("RF-%06d", nextReceipt++);
        sales.add(r);
        return receipt(r);
    }

    @Override
    public List<Receipt> recentSales(int limit) {
        return sales.stream().sorted(Comparator.comparing((S s) -> s.createdAt).reversed())
                .limit(limit).map(this::receipt).toList();
    }

    @Override
    public Receipt sale(String receiptNo) {
        return sales.stream().filter(s -> s.receiptNo.equalsIgnoreCase(receiptNo)).findFirst().map(this::receipt)
                .orElseThrow(() -> new BackendException("No receipt " + receiptNo));
    }

    private Receipt receipt(S s) {
        M m = s.memberId == null ? null : findM(s.memberId);
        List<ReceiptLine> lines = s.lines.stream().map(l -> new ReceiptLine(l.productId(), l.name(), l.qty(),
                l.unitPrice(), l.lineTotal(), l.r18(), s.refunded.getOrDefault(l.productId(), 0))).toList();
        return new Receipt(s.receiptNo, s.type, s.createdAt.format(TS), s.method, lines, s.total, s.gst,
                s.total.subtract(s.gst), s.savings, s.rounding, s.paid, s.tendered, s.change, s.authCode,
                s.ageVerified, m == null ? null : m.name, s.points, m == null ? null : m.points,
                Money.isTaxInvoice(s.total), s.buyerName, s.buyerId, s.originalNo, s.reason, store);
    }

    // ---------------------------------------------------------------- members

    @Override
    public List<Member> members(String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        return members.stream().filter(m -> q.isEmpty() || m.phone.contains(q) || m.name.toLowerCase().contains(q))
                .map(DemoBackend::json).toList();
    }

    @Override
    public Member addMember(String name, String phone, String email) {
        if (name == null || name.isBlank()) throw new BackendException("name: must not be blank");
        if (phone == null || !phone.matches("0\\d{7,10}")) throw new BackendException("phone: use an NZ phone number, e.g. 0211234567");
        if (members.stream().anyMatch(m -> m.phone.equals(phone))) throw new BackendException("A member with phone " + phone + " already exists");
        m(name.trim(), phone, blank(email), 0);
        return json(members.getLast());

    }

    // ------------------------------------------------------------- end of day

    @Override
    public EndOfDay endOfDay(LocalDate date) {
        int saleCount = 0, refundCount = 0, items = 0;
        BigDecimal gross = Money.ZERO, refunds = Money.ZERO, gst = Money.ZERO, eftpos = Money.ZERO;
        BigDecimal cashSales = Money.ZERO, cashRefunds = Money.ZERO, rounding = Money.ZERO, savings = Money.ZERO;
        for (S s : sales) {
            if (!s.createdAt.toLocalDate().equals(date)) continue;
            boolean cash = "CASH".equals(s.method);
            if ("SALE".equals(s.type)) {
                saleCount++;
                items += s.lines.stream().mapToInt(ReceiptLine::qty).sum();
                gross = gross.add(s.total); gst = gst.add(s.gst); savings = savings.add(s.savings);
                rounding = rounding.add(s.rounding);
                if (cash) cashSales = cashSales.add(s.paid); else eftpos = eftpos.add(s.paid);
            } else {
                refundCount++;
                refunds = refunds.add(s.total); gst = gst.subtract(s.gst); rounding = rounding.subtract(s.rounding);
                if (cash) cashRefunds = cashRefunds.add(s.paid); else eftpos = eftpos.subtract(s.paid);
            }
        }
        return new EndOfDay(date.toString(), saleCount, refundCount, items, gross, refunds, gross.subtract(refunds),
                gst, eftpos, cashSales, cashRefunds, FLOAT, FLOAT.add(cashSales).subtract(cashRefunds), rounding, savings);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
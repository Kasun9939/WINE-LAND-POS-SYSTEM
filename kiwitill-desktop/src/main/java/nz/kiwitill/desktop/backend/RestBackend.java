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

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Talks to the Wine Land Spring Boot server over its REST API (JSON over HTTP),
 * using Java's built-in HttpClient. Business rules (GST, stock, PIN...) live on the server.
 */
public class RestBackend implements PosBackend {

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public RestBackend(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Override
    public String describe() {
        return "Server " + baseUrl;
    }

    // ------------------------------------------------------------------ HTTP

    private Object call(String method, String path, Object body) {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(15));
        if (body != null) {
            req.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(Json.write(body)));
        } else {
            req.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> res;
        try {
            res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new BackendException("Can't reach the Wine Land server at " + baseUrl
                    + ". Is it running? (Or switch to Demo mode in Maintenance.)");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BackendException("Request was interrupted");
        }
        Object data = null;
        try {
            if (!res.body().isBlank()) data = Json.parse(res.body());
        } catch (RuntimeException e) {
            if (res.statusCode() < 400) throw new BackendException("Server sent something that isn't JSON");
        }
        if (res.statusCode() >= 400) {
            String msg = data instanceof Map<?, ?> m && m.get("error") != null
                    ? String.valueOf(m.get("error"))
                    : "Server error " + res.statusCode();
            throw new BackendException(msg);
        }
        return data;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ API

    @Override
    public StoreInfo store() {
        return storeInfo(obj(call("GET", "/api/store", null)));
    }

    @Override
    public List<Product> products(String query) {
        return list(call("GET", "/api/products?q=" + enc(query), null), RestBackend::product);
    }

    @Override
    public Product byBarcode(String barcode) {
        return product(obj(call("GET", "/api/products/barcode/" + enc(barcode), null)));
    }

    @Override
    public Product adjustStock(long productId, int delta, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("delta", delta);
        body.put("reason", reason);
        return product(obj(call("POST", "/api/products/" + productId + "/adjustments", body)));
    }

    @Override
    public Quote quote(List<CartLine> lines, Long memberId, String paymentMethod) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("lines", cartJson(lines));
        body.put("memberId", memberId);
        body.put("paymentMethod", paymentMethod);
        return quote(obj(call("POST", "/api/sales/quote", body)));
    }

    @Override
    public Receipt checkout(CheckoutRequest r) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("lines", cartJson(r.lines()));
        body.put("memberId", r.memberId());
        body.put("paymentMethod", r.paymentMethod());
        body.put("cashTendered", r.cashTendered());
        body.put("ageVerified", r.ageVerified());
        body.put("simulateDecline", r.simulateDecline());
        body.put("buyerName", r.buyerName());
        body.put("buyerIdentifier", r.buyerIdentifier());
        return receipt(obj(call("POST", "/api/sales", body)));
    }

    @Override
    public List<Receipt> recentSales(int limit) {
        return list(call("GET", "/api/sales?limit=" + limit, null), RestBackend::receipt);
    }

    @Override
    public Receipt sale(String receiptNo) {
        return receipt(obj(call("GET", "/api/sales/" + enc(receiptNo), null)));
    }

    @Override
    public Receipt refund(String receiptNo, List<CartLine> lines, String managerPin, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("lines", cartJson(lines));
        body.put("managerPin", managerPin);
        body.put("reason", reason);
        return receipt(obj(call("POST", "/api/sales/" + enc(receiptNo) + "/refunds", body)));
    }

    @Override
    public List<Member> members(String query) {
        return list(call("GET", "/api/members?q=" + enc(query), null), RestBackend::member);
    }

    @Override
    public Member addMember(String name, String phone, String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("phone", phone);
        body.put("email", email == null || email.isBlank() ? null : email);
        return member(obj(call("POST", "/api/members", body)));
    }

    @Override
    public EndOfDay endOfDay(LocalDate date) {
        Map<String, Object> m = obj(call("GET", "/api/reports/end-of-day?date=" + date, null));
        return new EndOfDay(str(m, "date"), integer(m, "saleCount"), integer(m, "refundCount"), integer(m, "itemsSold"),
                dec(m, "grossSales"), dec(m, "refunds"), dec(m, "netSales"), dec(m, "gstCollected"),
                dec(m, "eftposTotal"), dec(m, "cashSales"), dec(m, "cashRefunds"), dec(m, "cashFloat"),
                dec(m, "expectedCash"), dec(m, "roundingTotal"), dec(m, "memberSavings"));
    }

    // --------------------------------------------------------------- mapping

    private static List<Map<String, Object>> cartJson(List<CartLine> lines) {
        return lines.stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("productId", l.productId());
            m.put("qty", l.qty());
            return m;
        }).toList();
    }

    private static StoreInfo storeInfo(Map<String, Object> m) {
        return new StoreInfo(str(m, "name"), str(m, "gstNumber"), str(m, "address"));
    }

    private static Product product(Map<String, Object> m) {
        return new Product(lng(m, "id"), str(m, "barcode"), str(m, "name"), str(m, "category"), dec(m, "price"),
                dec(m, "memberPrice"), integer(m, "stockQty"), integer(m, "reorderLevel"), bool(m, "r18"),
                bool(m, "lowStock"));
    }

    private static Member member(Map<String, Object> m) {
        return new Member(lng(m, "id"), str(m, "name"), str(m, "phone"), str(m, "email"), integer(m, "points"),
                integer(m, "vouchers"));
    }

    private static Quote quote(Map<String, Object> m) {
        List<QuoteLine> lines = list(m.get("lines"), l -> new QuoteLine(lng(l, "productId"), str(l, "name"),
                integer(l, "qty"), dec(l, "unitPrice"), dec(l, "lineTotal"), bool(l, "r18")));
        return new Quote(lines, dec(m, "total"), dec(m, "gst"), dec(m, "exclGst"), dec(m, "memberSavings"),
                dec(m, "rounding"), dec(m, "amountDue"), bool(m, "containsR18"), bool(m, "taxInvoice"));
    }

    private static Receipt receipt(Map<String, Object> m) {
        List<ReceiptLine> lines = list(m.get("lines"), l -> new ReceiptLine(lng(l, "productId"), str(l, "name"),
                integer(l, "qty"), dec(l, "unitPrice"), dec(l, "lineTotal"), bool(l, "r18"), integer(l, "refundedQty")));
        Object points = m.get("memberPoints");
        return new Receipt(str(m, "receiptNo"), str(m, "type"), str(m, "createdAt"), str(m, "paymentMethod"), lines,
                dec(m, "total"), dec(m, "gst"), dec(m, "exclGst"), dec(m, "memberSavings"), dec(m, "rounding"),
                dec(m, "amountPaid"), dec(m, "tendered"), dec(m, "change"), str(m, "authCode"), bool(m, "ageVerified"),
                str(m, "memberName"), integer(m, "pointsEarned"),
                points == null ? null : ((BigDecimal) points).intValue(),
                bool(m, "taxInvoice"), str(m, "buyerName"), str(m, "buyerIdentifier"), str(m, "originalReceiptNo"),
                str(m, "refundReason"), m.get("store") == null ? null : storeInfo(obj(m.get("store"))));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object o) {
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> list(Object o, Function<Map<String, Object>, T> mapper) {
        if (o == null) return List.of();
        return ((List<Object>) o).stream().map(x -> mapper.apply((Map<String, Object>) x)).toList();
    }

    private static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : v.toString();
    }

    private static BigDecimal dec(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : (BigDecimal) v;
    }

    private static int integer(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? 0 : ((BigDecimal) v).intValue();
    }

    private static long lng(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? 0 : ((BigDecimal) v).longValue();
    }

    private static boolean bool(Map<String, Object> m, String k) {
        return Boolean.TRUE.equals(m.get(k));
    }
}
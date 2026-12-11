package nz.kiwitill.desktop.backend;

import nz.kiwitill.desktop.model.Models.CartLine;
import nz.kiwitill.desktop.model.Models.CheckoutRequest;
import nz.kiwitill.desktop.model.Models.EndOfDay;
import nz.kiwitill.desktop.model.Models.Member;
import nz.kiwitill.desktop.model.Models.Product;
import nz.kiwitill.desktop.model.Models.Quote;
import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.model.Models.StoreInfo;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything the till screens need. Two implementations:
 * <ul>
 *   <li>{@link RestBackend} - calls the Wine Land Spring Boot server (the real setup)</li>
 *   <li>{@link DemoBackend} - in-memory sample data, so the app runs with no server</li>
 * </ul>
 * Any failure is thrown as {@link BackendException} with a message the cashier can read.
 */
public interface PosBackend {

    String describe();

    StoreInfo store();

    List<Product> products(String query);

    Product byBarcode(String barcode);

    Product adjustStock(long productId, int delta, String reason);

    Quote quote(List<CartLine> lines, Long memberId, String paymentMethod);

    Receipt checkout(CheckoutRequest request);

    List<Receipt> recentSales(int limit);

    Receipt sale(String receiptNo);

    Receipt refund(String receiptNo, List<CartLine> lines, String managerPin, String reason);

    List<Member> members(String query);

    Member addMember(String name, String phone, String email);

    EndOfDay endOfDay(LocalDate date);
}

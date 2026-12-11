package nz.kiwitill.service;

import nz.kiwitill.dto.Dtos.CartLine;
import nz.kiwitill.dto.Dtos.CheckoutRequest;
import nz.kiwitill.dto.Dtos.Quote;
import nz.kiwitill.dto.Dtos.QuoteRequest;
import nz.kiwitill.dto.Dtos.Receipt;
import nz.kiwitill.dto.Dtos.RefundRequest;
import nz.kiwitill.model.Member;
import nz.kiwitill.model.PaymentMethod;
import nz.kiwitill.model.Product;
import nz.kiwitill.repo.MemberRepository;
import nz.kiwitill.repo.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional  // each test rolls back, so they don't affect each other
class CheckoutServiceTest {

    @Autowired CheckoutService checkout;
    @Autowired ProductRepository products;
    @Autowired MemberRepository members;

    private Product product(String barcode) {
        return products.findByBarcode(barcode).orElseThrow();
    }

    private CheckoutRequest cash(List<CartLine> lines, String tendered, boolean ageVerified) {
        return new CheckoutRequest(lines, null, PaymentMethod.CASH, new BigDecimal(tendered),
                ageVerified, false, null, null);
    }

    @Test
    void r18SaleNeedsIdCheck() {
        Product lager = product("9421000000011");
        assertThatThrownBy(() -> checkout.checkout(cash(List.of(new CartLine(lager.getId(), 1)), "50", false)))
                .isInstanceOf(PosException.class)
                .hasMessageContaining("ID check");
    }

    @Test
    void cashSaleRoundsGivesChangeAndReducesStock() {
        Product lager = product("9421000000011");          // $26.99
        int stockBefore = lager.getStockQty();

        Receipt r = checkout.checkout(cash(List.of(new CartLine(lager.getId(), 1)), "50.00", true));

        assertThat(r.total()).isEqualByComparingTo("26.99");
        assertThat(r.gst()).isEqualByComparingTo("3.52");
        assertThat(r.rounding()).isEqualByComparingTo("0.01");
        assertThat(r.amountPaid()).isEqualByComparingTo("27.00");
        assertThat(r.change()).isEqualByComparingTo("23.00");
        assertThat(r.receiptNo()).startsWith("KT-");
        assertThat(product("9421000000011").getStockQty()).isEqualTo(stockBefore - 1);
    }

    @Test
    void memberGetsMemberPriceAndNoRoundingOnEftpos() {
        Member aroha = members.findByPhone("0211234567").orElseThrow();
        Product wine = product("9421000000042");           // $15.99, member $12.99

        Quote q = checkout.quote(new QuoteRequest(List.of(new CartLine(wine.getId(), 2)), aroha.getId(),
                PaymentMethod.EFTPOS));

        assertThat(q.total()).isEqualByComparingTo("25.98");
        assertThat(q.memberSavings()).isEqualByComparingTo("6.00");
        assertThat(q.rounding()).isEqualByComparingTo("0.00");   // no rounding on EFTPOS
    }

    @Test
    void declinedEftposSavesNothing() {
        Product chips = product("9421000000127");
        int stockBefore = chips.getStockQty();
        CheckoutRequest req = new CheckoutRequest(List.of(new CartLine(chips.getId(), 1)), null,
                PaymentMethod.EFTPOS, null, false, true, null, null);

        assertThatThrownBy(() -> checkout.checkout(req)).hasMessageContaining("DECLINED");
        assertThat(product("9421000000127").getStockQty()).isEqualTo(stockBefore);
    }

    @Test
    void refundNeedsManagerPinAndRestocks() {
        Product chips = product("9421000000127");
        Receipt sale = checkout.checkout(cash(List.of(new CartLine(chips.getId(), 3)), "20.00", false));
        int stockAfterSale = product("9421000000127").getStockQty();

        assertThatThrownBy(() -> checkout.refund(sale.receiptNo(),
                new RefundRequest(List.of(new CartLine(chips.getId(), 1)), "0000", "Damaged")))
                .hasMessageContaining("PIN");

        Receipt refund = checkout.refund(sale.receiptNo(),
                new RefundRequest(List.of(new CartLine(chips.getId(), 1)), "1234", "Damaged"));

        assertThat(refund.type()).isEqualTo("REFUND");
        assertThat(refund.total()).isEqualByComparingTo("3.49");
        assertThat(product("9421000000127").getStockQty()).isEqualTo(stockAfterSale + 1);

        // can't refund more than was bought
        assertThatThrownBy(() -> checkout.refund(sale.receiptNo(),
                new RefundRequest(List.of(new CartLine(chips.getId(), 3)), "1234", "Again")))
                .hasMessageContaining("Only 2");
    }
}

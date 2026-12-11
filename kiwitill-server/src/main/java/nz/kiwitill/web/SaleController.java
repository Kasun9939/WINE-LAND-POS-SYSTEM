package nz.kiwitill.web;

import jakarta.validation.Valid;
import nz.kiwitill.dto.Dtos.CheckoutRequest;
import nz.kiwitill.dto.Dtos.Quote;
import nz.kiwitill.dto.Dtos.QuoteRequest;
import nz.kiwitill.dto.Dtos.Receipt;
import nz.kiwitill.dto.Dtos.RefundRequest;
import nz.kiwitill.service.CheckoutService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private final CheckoutService checkout;

    public SaleController(CheckoutService checkout) {
        this.checkout = checkout;
    }

    /** Price the current cart (totals, GST, member savings, cash rounding). Saves nothing. */
    @PostMapping("/quote")
    public Quote quote(@Valid @RequestBody QuoteRequest request) {
        return checkout.quote(request);
    }

    /** Complete a sale: ID check, stock check, payment, receipt. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Receipt checkout(@Valid @RequestBody CheckoutRequest request) {
        return checkout.checkout(request);
    }

    @GetMapping
    public List<Receipt> recent(@RequestParam(defaultValue = "10") int limit) {
        return checkout.recent(limit);
    }

    @GetMapping("/{receiptNo}")
    public Receipt find(@PathVariable String receiptNo) {
        return checkout.findReceipt(receiptNo);
    }

    /** Refund some or all items from a receipt (needs the manager PIN). */
    @PostMapping("/{receiptNo}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public Receipt refund(@PathVariable String receiptNo, @Valid @RequestBody RefundRequest request) {
        return checkout.refund(receiptNo, request);
    }
}

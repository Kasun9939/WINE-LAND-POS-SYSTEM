package nz.kiwitill.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;

/**
 * A line on a receipt. Name and price are copied from the product at the time of sale,
 * so old receipts don't change when prices change later.
 */
@Entity
public class SaleLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Sale sale;

    private Long productId;
    private String productName;
    private int qty;

    @Column(precision = 10, scale = 2) private BigDecimal unitPrice;
    @Column(precision = 10, scale = 2) private BigDecimal lineTotal;

    private boolean r18;

    /** How many of this line have already been refunded (sales only). */
    private int refundedQty;

    protected SaleLine() {
    }

    public SaleLine(Long productId, String productName, int qty, BigDecimal unitPrice, boolean r18) {
        this.productId = productId;
        this.productName = productName;
        this.qty = qty;
        this.unitPrice = unitPrice;
        this.lineTotal = unitPrice.multiply(BigDecimal.valueOf(qty));
        this.r18 = r18;
    }

    public int refundableQty() {
        return qty - refundedQty;
    }

    public Long getId() { return id; }
    public Sale getSale() { return sale; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getQty() { return qty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public boolean isR18() { return r18; }
    public int getRefundedQty() { return refundedQty; }

    void setSale(Sale sale) { this.sale = sale; }
    public void setRefundedQty(int refundedQty) { this.refundedQty = refundedQty; }
}

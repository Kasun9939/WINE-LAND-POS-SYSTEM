package nz.kiwitill.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;

@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String barcode;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String category;

    /** Shelf price, GST-inclusive (NZ retail prices always include GST). */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** Optional loyalty-member price, also GST-inclusive. */
    @Column(precision = 10, scale = 2)
    private BigDecimal memberPrice;

    private int stockQty;

    private int reorderLevel;

    /** True for alcohol: the cashier must confirm an ID check (18+). */
    private boolean r18;

    protected Product() {
        // for JPA
    }

    public Product(String barcode, String name, String category, BigDecimal price,
                   BigDecimal memberPrice, int stockQty, int reorderLevel, boolean r18) {
        this.barcode = barcode;
        this.name = name;
        this.category = category;
        this.price = price;
        this.memberPrice = memberPrice;
        this.stockQty = stockQty;
        this.reorderLevel = reorderLevel;
        this.r18 = r18;
    }

    /** Member price if the customer is a member and one is set, otherwise the shelf price. */
    public BigDecimal priceFor(boolean isMember) {
        return isMember && memberPrice != null ? memberPrice : price;
    }

    public boolean isLowStock() {
        return stockQty <= reorderLevel;
    }

    public Long getId() { return id; }
    public String getBarcode() { return barcode; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public BigDecimal getPrice() { return price; }
    public BigDecimal getMemberPrice() { return memberPrice; }
    public int getStockQty() { return stockQty; }
    public int getReorderLevel() { return reorderLevel; }
    public boolean isR18() { return r18; }

    public void setStockQty(int stockQty) { this.stockQty = stockQty; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setMemberPrice(BigDecimal memberPrice) { this.memberPrice = memberPrice; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }
}

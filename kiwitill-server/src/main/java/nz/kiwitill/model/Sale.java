package nz.kiwitill.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One transaction at the till. A refund is stored as its own Sale with type REFUND
 * (amounts stay positive; reports subtract refunds).
 */
@Entity
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String receiptNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SaleType type;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod paymentMethod;

    @ManyToOne
    private Member member;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleLine> lines = new ArrayList<>();

    /** GST-inclusive total of the goods. */
    @Column(precision = 10, scale = 2) private BigDecimal total;
    /** GST contained in the total (3/23 of the GST-inclusive amount). */
    @Column(precision = 10, scale = 2) private BigDecimal gst;
    @Column(precision = 10, scale = 2) private BigDecimal memberSavings = BigDecimal.ZERO;
    /** Cash rounding to the nearest 10c (zero for EFTPOS). */
    @Column(precision = 10, scale = 2) private BigDecimal rounding = BigDecimal.ZERO;
    /** What the customer actually paid (or was paid back for a refund). */
    @Column(precision = 10, scale = 2) private BigDecimal amountPaid;
    @Column(precision = 10, scale = 2) private BigDecimal tendered;
    @Column(precision = 10, scale = 2) private BigDecimal changeGiven;

    private String authCode;
    private boolean ageVerified;
    private int pointsEarned;

    /** Buyer details for a tax invoice (needed by GST-registered buyers on sales over $1,000). */
    private String buyerName;
    private String buyerIdentifier;

    /** For refunds: the receipt this refund belongs to, and why. */
    private String originalReceiptNo;
    private String refundReason;

    protected Sale() {
    }

    public Sale(SaleType type, PaymentMethod paymentMethod, LocalDateTime createdAt) {
        this.type = type;
        this.paymentMethod = paymentMethod;
        this.createdAt = createdAt;
    }

    public void addLine(SaleLine line) {
        line.setSale(this);
        lines.add(line);
    }

    public Long getId() { return id; }
    public String getReceiptNo() { return receiptNo; }
    public SaleType getType() { return type; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public Member getMember() { return member; }
    public List<SaleLine> getLines() { return lines; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getGst() { return gst; }
    public BigDecimal getMemberSavings() { return memberSavings; }
    public BigDecimal getRounding() { return rounding; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public BigDecimal getTendered() { return tendered; }
    public BigDecimal getChangeGiven() { return changeGiven; }
    public String getAuthCode() { return authCode; }
    public boolean isAgeVerified() { return ageVerified; }
    public int getPointsEarned() { return pointsEarned; }
    public String getBuyerName() { return buyerName; }
    public String getBuyerIdentifier() { return buyerIdentifier; }
    public String getOriginalReceiptNo() { return originalReceiptNo; }
    public String getRefundReason() { return refundReason; }

    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public void setMember(Member member) { this.member = member; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public void setGst(BigDecimal gst) { this.gst = gst; }
    public void setMemberSavings(BigDecimal memberSavings) { this.memberSavings = memberSavings; }
    public void setRounding(BigDecimal rounding) { this.rounding = rounding; }
    public void setAmountPaid(BigDecimal amountPaid) { this.amountPaid = amountPaid; }
    public void setTendered(BigDecimal tendered) { this.tendered = tendered; }
    public void setChangeGiven(BigDecimal changeGiven) { this.changeGiven = changeGiven; }
    public void setAuthCode(String authCode) { this.authCode = authCode; }
    public void setAgeVerified(boolean ageVerified) { this.ageVerified = ageVerified; }
    public void setPointsEarned(int pointsEarned) { this.pointsEarned = pointsEarned; }
    public void setBuyerName(String buyerName) { this.buyerName = buyerName; }
    public void setBuyerIdentifier(String buyerIdentifier) { this.buyerIdentifier = buyerIdentifier; }
    public void setOriginalReceiptNo(String originalReceiptNo) { this.originalReceiptNo = originalReceiptNo; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
}

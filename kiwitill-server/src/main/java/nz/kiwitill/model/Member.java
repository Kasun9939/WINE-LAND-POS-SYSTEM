package nz.kiwitill.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Loyalty club member: gets member prices, earns points, and collects $10 vouchers. */
@Entity
@Table(name = "loyalty_member")  // "member" is a reserved word in MySQL 8
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String phone;

    private String email;

    private int points;

    private int vouchers;   // $10 vouchers the member has

    protected Member() {
    }

    public Member(String name, String phone, String email) {
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    /** Add (or take back) points. Every 100 points turns into a $10 voucher. */
    public void addPoints(int delta) {
        this.points = Math.max(0, this.points + delta);
        while (this.points >= 100) {
            this.points -= 100;
            this.vouchers++;
        }
    }

    /** Add (or take back) vouchers. */
    public void addVouchers(int delta) {
        this.vouchers = Math.max(0, this.vouchers + delta);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public int getPoints() { return points; }
    public int getVouchers() { return vouchers; }
}
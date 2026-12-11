package nz.kiwitill.config;

import nz.kiwitill.model.Member;
import nz.kiwitill.model.Product;
import nz.kiwitill.repo.MemberRepository;
import nz.kiwitill.repo.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Loads sample products and members the first time the app starts with an empty database. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final ProductRepository products;
    private final MemberRepository members;

    public DataSeeder(ProductRepository products, MemberRepository members) {
        this.products = products;
        this.members = members;
    }

    @Override
    public void run(String... args) {
        if (products.count() > 0) {
            return;
        }
        products.saveAll(List.of(
                p("9421000000011", "Harbour Lager 12 x 330ml", "Beer", "26.99", "23.99", 40, 10, true),
                p("9421000000028", "Pacific Pale Ale 6 x 330ml", "Beer", "19.99", null, 24, 8, true),
                p("9421000000035", "Hazy IPA 4 x 440ml", "Beer", "22.49", "19.99", 6, 8, true),
                p("9421000000042", "Marlborough Sauvignon Blanc 750ml", "Wine", "15.99", "12.99", 36, 12, true),
                p("9421000000059", "Central Otago Pinot Noir 750ml", "Wine", "29.99", "26.99", 18, 6, true),
                p("9421000000066", "Hawke's Bay Rosé 750ml", "Wine", "17.49", null, 4, 6, true),
                p("9421000000073", "Classic Vodka 1L", "Spirits", "54.99", "49.99", 12, 4, true),
                p("9421000000080", "London Dry Gin 700ml", "Spirits", "62.99", null, 9, 4, true),
                p("9421000000097", "Single Malt Whisky 700ml", "Spirits", "89.99", "84.99", 5, 3, true),
                p("9421000000103", "Bourbon & Cola 10 x 250ml", "RTD", "28.99", "25.99", 30, 10, true),
                p("9421000000110", "Vodka Lime Soda 10 x 330ml", "RTD", "27.49", null, 22, 10, true),
                p("9421000000127", "Salted Potato Chips 150g", "Snacks", "3.49", null, 60, 15, false),
                p("9421000000134", "Roasted Peanuts 200g", "Snacks", "4.29", null, 35, 10, false),
                p("9421000000141", "Sparkling Water 1.25L", "Mixers", "2.39", null, 48, 12, false),
                p("9421000000158", "Tonic Water 4 x 300ml", "Mixers", "6.99", null, 20, 6, false),
                p("9421000000165", "Ice Bag 5kg", "Ice", "6.50", null, 25, 10, false)
        ));
        members.saveAll(List.of(
                new Member("Aroha Ngata", "0211234567", "aroha@example.com"),
                new Member("James Wilson", "0279876543", "james@example.com")
        ));
    }

    private static Product p(String barcode, String name, String category, String price, String memberPrice,
                             int stock, int reorder, boolean r18) {
        return new Product(barcode, name, category, new BigDecimal(price),
                memberPrice == null ? null : new BigDecimal(memberPrice), stock, reorder, r18);
    }
}

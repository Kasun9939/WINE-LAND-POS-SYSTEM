package nz.kiwitill.web;

import jakarta.validation.Valid;
import nz.kiwitill.dto.Dtos.StockAdjustment;
import nz.kiwitill.model.Product;
import nz.kiwitill.service.InventoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final InventoryService inventory;

    public ProductController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping
    public List<Product> search(@RequestParam(required = false) String q) {
        return inventory.search(q);
    }

    /** What the barcode scanner calls. */
    @GetMapping("/barcode/{barcode}")
    public Product byBarcode(@PathVariable String barcode) {
        return inventory.byBarcode(barcode);
    }

    @GetMapping("/low-stock")
    public List<Product> lowStock() {
        return inventory.lowStock();
    }

    @PostMapping("/{id}/adjustments")
    public Product adjust(@PathVariable Long id, @Valid @RequestBody StockAdjustment adjustment) {
        return inventory.adjust(id, adjustment);
    }
}

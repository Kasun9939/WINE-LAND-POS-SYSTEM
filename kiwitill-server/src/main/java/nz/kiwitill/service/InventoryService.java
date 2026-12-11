package nz.kiwitill.service;

import nz.kiwitill.dto.Dtos.StockAdjustment;
import nz.kiwitill.model.Product;
import nz.kiwitill.repo.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final ProductRepository products;

    public InventoryService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<Product> search(String q) {
        return q == null || q.isBlank() ? products.findAllByOrderByCategoryAscNameAsc() : products.search(q.trim());
    }

    @Transactional(readOnly = true)
    public Product byBarcode(String barcode) {
        return products.findByBarcode(barcode)
                .orElseThrow(() -> PosException.notFound("No product with barcode " + barcode));
    }

    @Transactional(readOnly = true)
    public List<Product> lowStock() {
        return products.findLowStock();
    }

    /** Delivery received (+), stocktake correction (+/-), damaged or stolen (-). */
    public Product adjust(Long productId, StockAdjustment adj) {
        Product p = products.findById(productId)
                .orElseThrow(() -> PosException.notFound("No product with id " + productId));
        int newQty = p.getStockQty() + adj.delta();
        if (newQty < 0) {
            throw PosException.badRequest("Stock can't go below zero (" + p.getStockQty() + " on hand)");
        }
        p.setStockQty(newQty);
        log.info("Stock adjusted: {} {} ({}), now {}", p.getName(), adj.delta(), adj.reason(), newQty);
        return p;
    }
}

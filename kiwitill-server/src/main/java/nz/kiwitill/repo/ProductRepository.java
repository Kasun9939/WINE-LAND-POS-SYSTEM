package nz.kiwitill.repo;

import nz.kiwitill.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByBarcode(String barcode);

    @Query("""
            select p from Product p
            where lower(p.name) like lower(concat('%', :q, '%'))
               or p.barcode like concat(:q, '%')
               or lower(p.category) = lower(:q)
            order by p.category, p.name
            """)
    List<Product> search(@Param("q") String q);

    @Query("select p from Product p where p.stockQty <= p.reorderLevel order by p.stockQty")
    List<Product> findLowStock();

    List<Product> findAllByOrderByCategoryAscNameAsc();
}

package nz.kiwitill.repo;

import nz.kiwitill.model.Sale;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    Optional<Sale> findByReceiptNo(String receiptNo);

    List<Sale> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    List<Sale> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

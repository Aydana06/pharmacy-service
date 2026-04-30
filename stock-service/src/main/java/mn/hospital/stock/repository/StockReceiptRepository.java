package mn.hospital.stock.repository;

import mn.hospital.stock.domain.StockReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface StockReceiptRepository extends JpaRepository<StockReceipt, UUID> {
    /** Idempotency шалгах */
    Optional<StockReceipt> findByMessageId(String messageId);
}

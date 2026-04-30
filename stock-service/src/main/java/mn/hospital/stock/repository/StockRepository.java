package mn.hospital.stock.repository;

import mn.hospital.stock.domain.Stock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StockRepository extends JpaRepository<Stock, UUID> {

    Optional<Stock> findByMedicineIdAndLocation(UUID medicineId, String location);

    List<Stock> findByLocation(String location);

    @Query("SELECT s FROM Stock s WHERE s.quantity <= :threshold ORDER BY s.quantity ASC")
    List<Stock> findLowStockItems(@Param("threshold") int threshold);
}

package mn.hospital.consumption.repository;

import mn.hospital.consumption.domain.Consumption;
import mn.hospital.consumption.dto.response.ConsumptionReportItem;
import mn.hospital.consumption.dto.response.DailyConsumptionDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ConsumptionRepository extends JpaRepository<Consumption, UUID> {

        Optional<Consumption> findByMessageId(String messageId);

        // Summary report
        @Query("""
                        SELECT new mn.hospital.consumption.dto.response.ConsumptionReportItem(
                            c.medicineName,
                            SUM(c.quantity),
                            COUNT(c)
                        )
                        FROM Consumption c
                        WHERE c.consumedAt BETWEEN :from AND :to
                        GROUP BY c.medicineId, c.medicineName
                        ORDER BY SUM(c.quantity) DESC
                        """)
        List<ConsumptionReportItem> findSummaryByPeriod(
                        @Param("from") LocalDateTime from,
                        @Param("to") LocalDateTime to);

        // Daily pivot report
        @Query("""
                        SELECT new mn.hospital.consumption.dto.response.DailyConsumptionDto(
                            CAST(c.consumedAt AS LocalDate),
                            c.medicineName,
                            COUNT(c)
                        )
                        FROM Consumption c
                        WHERE c.consumedAt BETWEEN :from AND :to
                        GROUP BY CAST(c.consumedAt AS LocalDate), c.medicineName
                        ORDER BY CAST(c.consumedAt AS LocalDate)
                        """)
        List<DailyConsumptionDto> findDailyConsumption(
                        @Param("from") LocalDateTime from,
                        @Param("to") LocalDateTime to);
}

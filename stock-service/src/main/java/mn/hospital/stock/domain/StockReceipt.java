package mn.hospital.stock.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "stock_receipts")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class StockReceipt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "medicine_name", nullable = false)
    private String medicineName;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "received_by", nullable = false)
    private UUID receivedBy;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    private String note;

    /** Идемпотент: нэг message-г хоёр удаа боловсруулахаас сэргийлнэ */
    @Column(name = "message_id", unique = true)
    private String messageId;
}

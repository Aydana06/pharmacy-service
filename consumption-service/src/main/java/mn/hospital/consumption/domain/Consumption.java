package mn.hospital.consumption.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Эмчилгээний явцад зарцуулагдсан материалын бүртгэл.
 * RabbitMQ-с material.consumed message хүлээн авсны дараа хадгалагдана.
 */
@Entity
@Table(name = "consumptions")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class Consumption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "medicine_name", nullable = false)
    private String medicineName;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "treatment_id")
    private UUID treatmentId;

    @Column(name = "nurse_id", nullable = false)
    private UUID nurseId;

    @Column(name = "consumed_at", nullable = false)
    private LocalDateTime consumedAt;

    private String note;

    /** Idempotency: нэг message хоёр удаа боловсруулахаас сэргийлнэ */
    @Column(name = "message_id", unique = true)
    private String messageId;
}

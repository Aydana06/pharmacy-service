package mn.hospital.stock.event;

import lombok.*;
import java.util.UUID;

/** material.consumed routing key дээр publish хийгдэнэ */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class MaterialConsumedMessage {
    private String messageId;       // idempotency key
    private UUID medicineId;
    private String medicineName;
    private int quantity;
    private UUID treatmentId;
    private UUID nurseId;
    private String note;
    private String timestamp;
}

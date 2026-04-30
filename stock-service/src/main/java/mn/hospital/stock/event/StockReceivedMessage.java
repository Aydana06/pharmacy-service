package mn.hospital.stock.event;

import lombok.*;
import java.util.UUID;

/** stock.received routing key дээр publish хийгдэнэ */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class StockReceivedMessage {
    private String messageId;       // UUID string — idempotency key
    private UUID medicineId;
    private String medicineName;
    private int quantity;
    private UUID receivedBy;
    private String note;
    private String timestamp;
}

package mn.hospital.stock.event;

import lombok.*;
import java.util.UUID;

/** stock.low_alert routing key дээр publish хийгдэнэ */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LowStockAlertMessage {
    private UUID stockId;
    private UUID medicineId;
    private String medicineName;
    private int currentQuantity;
    private int threshold;
    private String location;
    private String timestamp;
}

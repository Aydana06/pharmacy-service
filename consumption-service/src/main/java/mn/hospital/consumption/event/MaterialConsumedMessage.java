package mn.hospital.consumption.event;

import lombok.*;
import java.util.UUID;

/**
 * stock-service-с material.consumed routing key-р ирдэг message.
 * Энэ класс нь stock-service-ийн MaterialConsumedMessage-тай бүтцийн хувьд ижил байна.
 * Хэрэв сервисүүдийн тоо олширвал нийтлэг shared-lib module үүсгэхийг зөвлөнө.
 */
@Data @NoArgsConstructor @AllArgsConstructor
public class MaterialConsumedMessage {
    private String messageId;
    private UUID medicineId;
    private String medicineName;
    private int quantity;
    private UUID treatmentId;
    private UUID nurseId;
    private String note;
    private String timestamp;
}

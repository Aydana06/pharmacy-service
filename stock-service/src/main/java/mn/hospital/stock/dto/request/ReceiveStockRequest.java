package mn.hospital.stock.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor
public class ReceiveStockRequest {

    @NotNull(message = "medicineId заавал оруулна уу")
    private UUID medicineId;

    @Min(value = 1, message = "Тоо хэмжээ 1-ээс их байна")
    @Max(value = 10000, message = "Нэг удаад 10000-аас их бараа хүлээж авах боломжгүй")
    private int quantity;

    private String note;
}

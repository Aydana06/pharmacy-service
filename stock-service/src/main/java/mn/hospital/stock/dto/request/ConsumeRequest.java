package mn.hospital.stock.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor
public class ConsumeRequest {

    @NotNull(message = "medicineId заавал оруулна уу")
    private UUID medicineId;

    @Min(value = 1, message = "Зарцуулах тоо 1-ээс их байна")
    private int quantity;

    private UUID treatmentId;

    @Size(max = 500)
    private String note;
}

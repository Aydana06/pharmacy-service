package mn.hospital.medicine.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor
public class CreateMedicineRequest {

    @NotBlank(message = "Эмийн нэр заавал оруулна уу")
    @Size(max = 255, message = "Нэр 255 тэмдэгтээс хэтрэхгүй байна")
    private String name;

    @NotBlank(message = "Хэмжих нэгж заавал оруулна уу")
    @Size(max = 50)
    private String unit;

    @DecimalMin(value = "0.0", inclusive = false, message = "Үнэ 0-ээс их байна")
    @Digits(integer = 10, fraction = 2, message = "Үнэ формат буруу")
    private BigDecimal price;
}

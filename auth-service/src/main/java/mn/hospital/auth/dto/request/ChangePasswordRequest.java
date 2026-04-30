package mn.hospital.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public class ChangePasswordRequest {

    @NotBlank(message = "Хуучин нууц үг заавал оруулна уу")
    private String oldPassword;

    @NotBlank(message = "Шинэ нууц үг заавал оруулна уу")
    @Size(min = 6, max = 100, message = "Нууц үг хамгийн багадаа 6 тэмдэгт байна")
    private String newPassword;
}

package mn.hospital.auth.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RegisterRequest {

    @NotBlank(message = "Username заавал оруулна уу")
    @Size(min = 3, max = 50, message = "Username 3–50 тэмдэгт байна")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username зөвхөн үсэг, тоо, '_' агуулна")
    private String username;

    @NotBlank(message = "Нууц үг заавал оруулна уу")
    @Size(min = 6, max = 100, message = "Нууц үг хамгийн багадаа 6 тэмдэгт байна")
    private String password;

    @NotBlank(message = "Role заавал оруулна уу")
    @Pattern(regexp = "^(NURSE|ADMIN)$", message = "Role нь NURSE эсвэл ADMIN байна")
    private String role;

    @Size(max = 255)
    private String fullName;

    @Email(message = "Email формат буруу")
    private String email;
}

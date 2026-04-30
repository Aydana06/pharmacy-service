package mn.hospital.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

    @NotBlank(message = "Username заавал оруулна уу")
    private String username;

    @NotBlank(message = "Password заавал оруулна уу")
    private String password;
}

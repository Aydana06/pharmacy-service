package mn.hospital.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mn.hospital.auth.config.JwtUtil;
import mn.hospital.auth.dto.LoginRequest;

import mn.hospital.auth.dto.LoginResponse;
import mn.hospital.auth.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Нэвтрэх API")
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;

    /**
     * POST /api/v1/auth/login
     * Username + password → BCrypt verify → JWT token
     */
    @PostMapping("/login")
    @Operation(summary = "Нэвтрэх — JWT token авах")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(userService.login(req));
    }

    /**
     * GET /api/v1/auth/validate
     * JWT token хүчинтэй эсэхийг шалгах (gateway internal use)
     */
    @GetMapping("/validate")
    @Operation(summary = "JWT token шалгах")
    public ResponseEntity<Map<String, Boolean>> validate(
            @RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.ok(Map.of("valid", false));
        }
        return ResponseEntity.ok(Map.of("valid", jwtUtil.isValid(authHeader.substring(7))));
    }
}

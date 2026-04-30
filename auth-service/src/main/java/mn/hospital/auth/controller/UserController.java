package mn.hospital.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mn.hospital.auth.dto.UserResponse;
import mn.hospital.auth.dto.request.ChangePasswordRequest;
import mn.hospital.auth.dto.request.RegisterRequest;
import mn.hospital.auth.service.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Хэрэглэгч удирдах endpoint-ууд.
 *
 * Аюулгүй байдлын тэмдэглэл:
 * - Auth-service нь JWT-г өөрөө үүсгэдэг тул X-User-Role header-т итгэнэ
 * (Gateway энэ header-г JWT-аас extract хийж inject хийдэг)
 * - Response-д password hash хэзээ ч гарахгүй (UserResponse ашиглана)
 */
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "Хэрэглэгч удирдах API (ADMIN)")
public class UserController {

    private final UserManagementService userManagementService;

    @Operation(summary = "Бүх хэрэглэгчдийн жагсаалт")
    @GetMapping
    public ResponseEntity<List<UserResponse>> findAll() {
        List<UserResponse> users = userManagementService.findAll()
                .stream().map(UserResponse::from).toList();
        return ResponseEntity.ok(users);
    }

    @Operation(summary = "Шинэ хэрэглэгч бүртгэх")
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UserResponse.from(userManagementService.register(req)));
    }

    @PutMapping("/{userId}/change-password")
    @Operation(summary = "Нууц үг солих")
    public ResponseEntity<Map<String, String>> changePassword(
            @PathVariable UUID userId,
            @Valid @RequestBody ChangePasswordRequest req,
            @RequestHeader(value = "X-User-Id", required = false) String requesterId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        // Өөрийн нууц үг солих эсвэл ADMIN бол зөвшөөрнэ
        boolean isOwnAccount = userId.toString().equals(requesterId);
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        if (!isOwnAccount && !isAdmin) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Зөвшөөрөл байхгүй"));
        }
        userManagementService.changePassword(userId, req);
        return ResponseEntity.ok(Map.of("message", "Нууц үг амжилттай солигдлоо"));
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Хэрэглэгч идэвхгүй болгох (soft delete)")
    public ResponseEntity<Void> disable(
            @PathVariable UUID userId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        requireAdmin(role);
        userManagementService.disableUser(userId);
        return ResponseEntity.noContent().build();
    }

    private void requireAdmin(String role) {
        if (!"ADMIN".equalsIgnoreCase(role)) {
            throw new mn.hospital.auth.exception.InvalidCredentialsException(
                    "Энэ үйлдэл ADMIN role шаардана");
        }
    }
}

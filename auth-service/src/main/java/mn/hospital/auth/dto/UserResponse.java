package mn.hospital.auth.dto;

import mn.hospital.auth.domain.User;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Response DTO - password талбар хэзээ ч гарахгүй.
 */
public record UserResponse(
        UUID id,
        String username,
        String role,
        String fullName,
        String email,
        boolean enabled,
        LocalDateTime createdAt) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.getFullName(),
                user.getEmail(),
                user.isEnabled(),
                user.getCreatedAt());
    }
}

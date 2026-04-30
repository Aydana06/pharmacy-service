package mn.hospital.auth.domain;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Системийн хэрэглэгчийн entity.
 * password талбарт BCrypt hash хадгалагдана
 */
@Entity
@Table(name = "users")
@EntityListeners(AuditingEntityListener.class)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /** BCrypt hash - plaintext нууц үг хэзээ ч хадгалагдахгүй */
    @Column(nullable = false, length = 255)
    private String password;

    /** NURSE | ADMIN */
    @Column(nullable = false, length = 20)
    private String role;

    @Column(name = "full_name")
    private String fullName;

    @Column(unique = true)
    private String email;

    @Builder.Default
    @Column(nullable = false)
    private boolean enabled = true;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

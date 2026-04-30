package mn.hospital.auth.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.auth.domain.User;
import mn.hospital.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application startup-д default хэрэглэгчдийг шалгаж, байхгүй бол үүсгэнэ.
 *
 * Яагаад Flyway SQL seed-ийн хажуугаар энийг ашиглах вэ?
 * → Flyway-д BCrypt hash hardcode байна (засварлахад хэцүү).
 * Энэ class нь ENV variable-аас нууц үгийг уншиж, Runtime-д hash хийнэ.
 * Тиймээс production-д зөвхөн ENV variable-г өөрчлөхөд хангалттай.
 *
 * Аюулгүй байдал:
 * - DB-д зөвхөн BCrypt hash хадгалагдана
 * - Аль хэдийн байгаа хэрэглэгчийг дахин үүсгэхгүй
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.nurse-username:nurse1}")
    private String nurseUsername;

    @Value("${app.seed.nurse-password:nurse}")
    private String nursePassword;

    @Value("${app.seed.admin-username:admin1}")
    private String adminUsername;

    @Value("${app.seed.admin-password:admin}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedUser(nurseUsername, nursePassword, "NURSE", "Сувилагч Нэгдүгээр", "nurse1@num-hospital.mn");
        seedUser(adminUsername, adminPassword, "ADMIN", "Систем Администратор", "admin1@num-hospital.mn");
    }

    private void seedUser(String username, String password, String role,
            String fullName, String email) {
        if (userRepository.existsByUsername(username)) {
            log.debug("[DataInitializer] Хэрэглэгч аль хэдийн байна: {}", username);
            return;
        }

        // Runtime-д BCrypt hash үүсгэнэ
        String hashedPassword = passwordEncoder.encode(password);

        User user = User.builder()
                .username(username)
                .password(hashedPassword)
                .role(role)
                .fullName(fullName)
                .email(email)
                .enabled(true)
                .build();

        userRepository.save(user);
        log.info("[DataInitializer] Шинэ хэрэглэгч үүслээ: username={}, role={}", username, role);
    }
}

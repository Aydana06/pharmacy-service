package mn.hospital.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.auth.config.JwtUtil;
import mn.hospital.auth.domain.User;
import mn.hospital.auth.dto.LoginRequest;
import mn.hospital.auth.dto.LoginResponse;
import mn.hospital.auth.exception.InvalidCredentialsException;
import mn.hospital.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Нэвтрэлтийн бизнес логик.
 *
 * BCrypt шалгалт:
 * passwordEncoder.matches(plaintext, bcryptHash)
 * → plaintext-г дахин encode хийгээд hash-тай харьцуулна
 * → хурд: ~300ms (strength=12) - brute-force-г удаашруулна
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest req) {

        // 1. Username-аар хэрэглэгч хайна (enabled=true шаардлагатай)
        User user = userRepository.findByUsernameAndEnabledTrue(req.getUsername())
                .orElseThrow(() -> {
                    // Аюулгүй байдал: "username олдсонгүй" гэж ялгаж хэлэхгүй
                    log.warn("[Auth] Нэвтрэлт амжилтгүй - username олдсонгүй: {}", req.getUsername());
                    return new InvalidCredentialsException("Нэвтрэх нэр эсвэл нууц үг буруу");
                });

        // 2. BCrypt шалгалт: plaintext → hash харьцуулна
        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            log.warn("[Auth] Нэвтрэлт амжилтгүй - нууц үг буруу: username={}", req.getUsername());
            throw new InvalidCredentialsException("Нэвтрэх нэр эсвэл нууц үг буруу");
        }

        // 3. JWT token үүсгэнэ
        String token = jwtUtil.generate(user.getId(), user.getRole());

        log.info("[Auth] Амжилттай нэвтэрлээ: username={}, role={}", user.getUsername(), user.getRole());

        return new LoginResponse(token, user.getRole(), user.getId().toString());
    }
}

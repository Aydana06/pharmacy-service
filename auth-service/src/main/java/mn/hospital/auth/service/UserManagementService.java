package mn.hospital.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.auth.domain.User;
import mn.hospital.auth.dto.request.ChangePasswordRequest;
import mn.hospital.auth.dto.request.RegisterRequest;
import mn.hospital.auth.exception.DuplicateUserException;
import mn.hospital.auth.exception.InvalidCredentialsException;
import mn.hospital.auth.exception.ResourceNotFoundException;
import mn.hospital.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserManagementService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** Шинэ хэрэглэгч бүртгэх (зөвхөн ADMIN хийж болно) */
    @Transactional
    public User register(RegisterRequest req) {
        if (userRepository.existsByUsername(req.getUsername())) {
            throw new DuplicateUserException("'" + req.getUsername() + "' нэртэй хэрэглэгч аль хэдийн байна");
        }
        if (req.getEmail() != null && userRepository.existsByEmail(req.getEmail())) {
            throw new DuplicateUserException("Энэ email аль хэдийн бүртгэгдсэн");
        }

        User user = User.builder()
                .username(req.getUsername())
                .password(passwordEncoder.encode(req.getPassword())) // BCrypt hash
                .role(req.getRole())
                .fullName(req.getFullName())
                .email(req.getEmail())
                .enabled(true)
                .build();

        User saved = userRepository.save(user);
        log.info("[UserMgmt] Шинэ хэрэглэгч бүртгэгдлээ: username={}, role={}", saved.getUsername(), saved.getRole());
        return saved;
    }

    /** Нууц үг солих - хуучин нууц үгийг баталгаажуулсны дараа */
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Хэрэглэгч олдсонгүй"));

        // Хуучин нууц үг зөв эсэхийг шалгана
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Хуучин нууц үг буруу");
        }

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);
        log.info("[UserMgmt] Нууц үг солигдлоо: userId={}", userId);
    }

    /** Хэрэглэгч идэвхгүй болгох (устгахгүй - soft delete) */
    @Transactional
    public void disableUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Хэрэглэгч олдсонгүй: " + userId));
        user.setEnabled(false);
        userRepository.save(user);
        log.info("[UserMgmt] Хэрэглэгч идэвхгүй болгогдлоо: username={}", user.getUsername());
    }

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return userRepository.findAll();
    }
}

package org.wolvitor.common.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.wolvitor.common.auth.RateLimiter;
import org.wolvitor.dtos.Auth.NewPasswordDTO;
import org.wolvitor.dtos.Auth.UserCreateDTO;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.wolvitor.common.utils.AuthUtils.checkPassword;
import static org.wolvitor.common.utils.AuthUtils.encryptPassword;
import static org.wolvitor.common.utils.AuthUtils.generateRandomCode;

@Service
@RequiredArgsConstructor
public class UserService {

    static final Duration RESET_CODE_LIFETIME = Duration.ofMinutes(30);

    // At most 3 reset mails per address and hour, at most 10 reset attempts
    // per address within 15 minutes.
    private static final int RESET_MAILS_PER_WINDOW = 3;
    private static final Duration RESET_MAIL_WINDOW = Duration.ofHours(1);
    private static final int RESET_ATTEMPTS_PER_WINDOW = 10;
    private static final Duration RESET_ATTEMPT_WINDOW = Duration.ofMinutes(15);

    private final UserRepository userRepository;

    private final InviteTokenService inviteTokenService;

    private final RateLimiter rateLimiter;

    @Autowired
    private JavaMailSender mailSender;

    // Swappable in tests; production uses the system clock.
    private Clock clock = Clock.systemUTC();

    void setClock(Clock clock) {
        this.clock = clock;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(long id){
        Optional<User> optionalUser = this.userRepository.findById(id);
        return optionalUser.orElse(null);
    }

    /**
     * Creates an account that still has to be approved. Consuming the invite
     * code and saving the user happen in one transaction: if saving fails,
     * the code stays usable.
     */
    @Transactional
    public ResponseEntity<Boolean> saveUser (UserCreateDTO user){
        if (user == null || isBlank(user.getName()) || isBlank(user.getLoginCode())) {
            return ResponseEntity.ok().body(false);
        }
        if (!inviteTokenService.useCode(user.getInviteCode())) {
            return ResponseEntity.ok().body(false);
        }

        User userToSave = new User();
        userToSave.setName(user.getName());
        userToSave.setEmail(user.getEmail());
        userToSave.setLoginCode(encryptPassword(user.getLoginCode()));
        userToSave.setAccepted(false);

        userRepository.save(userToSave);
        return ResponseEntity.ok().body(true);
    }

    public void deleteUserById(long id) {
        userRepository.deleteById(id);
    }

    /**
     * Mails a one-time reset code. Always answers true for a well-formed
     * request, whether or not an account uses that address, so the endpoint
     * can't be used to find out which addresses are registered.
     */
    public boolean sendResetMail(String email) {
        if (isBlank(email)) {
            return false;
        }
        if (!rateLimiter.tryAcquire("reset-mail:" + normalize(email), RESET_MAILS_PER_WINDOW, RESET_MAIL_WINDOW)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many reset requests. Try again later.");
        }

        User user = userRepository.findByEmail(email);
        if (user == null) {
            return true;
        }

        String resetCode = generateRandomCode(18);
        user.setResetCode(encryptPassword(resetCode));
        user.setResetCodeExpiresAt(Instant.now(clock).plus(RESET_CODE_LIFETIME));
        userRepository.save(user);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("Password Reset");
        message.setText("Your password reset code is: " + resetCode
                + "\n\nIt is valid for " + RESET_CODE_LIFETIME.toMinutes() + " minutes and can be used once.");
        message.setFrom("noreply@potioncraft.info");

        mailSender.send(message);
        return true;
    }

    public boolean resetPassword(NewPasswordDTO dto) {
        if (dto == null || isBlank(dto.getEmail()) || isBlank(dto.getCode()) || isBlank(dto.getNewPassword())) {
            return false;
        }
        String limiterKey = "reset:" + normalize(dto.getEmail());
        if (!rateLimiter.tryAcquire(limiterKey, RESET_ATTEMPTS_PER_WINDOW, RESET_ATTEMPT_WINDOW)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again later.");
        }

        User user = userRepository.findByEmail(dto.getEmail());
        if (user == null || user.getResetCode() == null || user.getResetCodeExpiresAt() == null) {
            return false;
        }
        if (Instant.now(clock).isAfter(user.getResetCodeExpiresAt())) {
            return false;
        }
        if (!checkPassword(dto.getCode(), user.getResetCode())) {
            return false;
        }
        if (!dto.getNewPassword().equals(dto.getConfirmedPassword())) {
            return false;
        }

        user.setLoginCode(encryptPassword(dto.getNewPassword()));
        user.setResetCode(null);
        user.setResetCodeExpiresAt(null);
        userRepository.save(user);
        rateLimiter.reset(limiterKey);
        return true;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

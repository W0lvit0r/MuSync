package org.wolvitor.common.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.wolvitor.dtos.Auth.LoginSuccessfulDTO;
import org.wolvitor.dtos.Auth.SignInDTO;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.*;

@Component
public class AuthUtils {

    private static final Logger log = LoggerFactory.getLogger(AuthUtils.class);

    // HMAC-SHA256 wants a key at least as long as its 256-bit output.
    private static final int MIN_SECRET_LENGTH = 32;

    private static final String ISSUER = "MusicSync";

    private static final long TOKEN_LIFETIME_MS = 3_600_000L; // one hour

    // A precomputed hash of a random value. Checked when the user name doesn't
    // exist, so a failed login takes the same time either way and the response
    // time doesn't reveal which user names are registered.
    private static final String DUMMY_HASH = BCrypt.hashpw(UUID.randomUUID().toString(), BCrypt.gensalt());

    private static Algorithm algorithm;

    private static final SecureRandom secureRandom = new SecureRandom();

    private static UserRepository userRepository;

    // The signing secret comes from the JWT_SECRET environment variable, never
    // from source. Startup fails if it is missing or too short, so the server
    // can't come up signing tokens with a guessable key.
    @Autowired
    public AuthUtils(UserRepository userRepository, @Value("${JWT_SECRET:}") String jwtSecret) {
        if (jwtSecret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("JWT_SECRET must be set to at least "
                    + MIN_SECRET_LENGTH + " characters.");
        }
        AuthUtils.userRepository = userRepository;
        AuthUtils.algorithm = Algorithm.HMAC256(jwtSecret);
    }

    /**
     * Verifies a token and returns the id of the user it was issued to.
     * The user id lives in the token's subject, so the server never has to
     * trust an id sent by the client. Returns empty for any invalid, expired
     * or foreign token instead of throwing, so callers can answer 401.
     */
    public static Optional<Long> verifyAndGetUserId(String jwt) {
        if (jwt == null || jwt.isBlank()) {
            return Optional.empty();
        }
        try {
            JWTVerifier verifier = JWT.require(algorithm)
                    .withIssuer(ISSUER)
                    .build();
            DecodedJWT decoded = verifier.verify(jwt);
            return Optional.of(Long.parseLong(decoded.getSubject()));
        } catch (JWTVerificationException | NumberFormatException | NullPointerException e) {
            return Optional.empty();
        }
    }

    public static boolean verifyJWT(String jwt) {
        return verifyAndGetUserId(jwt).isPresent();
    }

    public static String createToken(Long userId) {
        return JWT.create()
                .withIssuer(ISSUER)
                .withSubject(String.valueOf(userId))
                .withIssuedAt(new Date())
                .withExpiresAt(new Date(System.currentTimeMillis() + TOKEN_LIFETIME_MS))
                .withJWTId(UUID.randomUUID().toString())
                .sign(algorithm);
    }

    public static LoginSuccessfulDTO attemptLogin(SignInDTO dto) {
        if (dto == null || dto.getUserName() == null || dto.getLoginCode() == null) {
            throw invalidCredentials();
        }

        List<User> users = userRepository.findAll().stream()
                .filter(user -> dto.getUserName().equals(user.getName()))
                .toList();

        if (users.isEmpty()) {
            checkPassword(dto.getLoginCode(), DUMMY_HASH);
            log.info("Login failed: no user named '{}'", printable(dto.getUserName()));
            throw invalidCredentials();
        }

        for (User user : users) {
            if (user.getLoginCode() != null && checkPassword(dto.getLoginCode(), user.getLoginCode())) {
                if (!user.isAccepted()) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User not yet approved.");
                }
                return new LoginSuccessfulDTO(user.getId(), user.getName(), createToken(user.getId()));
            }
        }

        log.info("Login failed: wrong password for user name '{}'", printable(dto.getUserName()));
        throw invalidCredentials();
    }

    // The user name comes straight from the request: strip control characters
    // so it can't forge extra log lines.
    private static String printable(String value) {
        return value.replaceAll("\\p{Cntrl}", "?");
    }

    private static ResponseStatusException invalidCredentials() {
        // One message for unknown user and wrong password alike.
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid user name or password.");
    }

    public static boolean checkPassword(String password, String hashedPassword) {
        return BCrypt.checkpw(password, hashedPassword);
    }

    public static String encryptPassword(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }

    public static String generateRandomCode(int numBytes) {
        byte[] randomBytes = new byte[numBytes];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }
}

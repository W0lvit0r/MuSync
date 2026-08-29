package org.wolvitor.common.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Component;
import org.wolvitor.dtos.Auth.LoginSuccessfulDTO;
import org.wolvitor.dtos.Auth.SignInDTO;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;
import java.security.SecureRandom;
import java.util.Base64;

import java.util.*;

@Component
public class AuthUtils {

    private static final Algorithm algorithm = Algorithm.HMAC256("dacot");

    private static final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    private static UserRepository userRepository;

    @Autowired
    public AuthUtils(UserRepository userRepository) {
        AuthUtils.userRepository = userRepository;
    }

    public static boolean verifyJWT(String jwt, int minimalStrengthRequired) {
        try {
            JWTVerifier verifier = JWT.require(algorithm)
                    .withIssuer("MusicSync")
                    .build();
            DecodedJWT djwt = verifier.verify(jwt);
            return true;
        } catch (RuntimeException e) {
            throw new RuntimeException(e);
        }
    }

    public static LoginSuccessfulDTO attemptLogin(SignInDTO dto) {
        List<User> users = userRepository.findAll().stream().filter(user -> user.getName().equals(dto.getUserName())).toList();

        for (User user : users) {
            if(checkPassword(dto.getLoginCode(), user.getLoginCode())) {
                if(!user.isAccepted()) {
                    throw new RuntimeException("User not yet approved.");
                }
                String jwt = JWT.create()
                        .withIssuer("MusicSync")
                        .withSubject("MusicSync User")
                        .withIssuedAt(new Date())
                        .withExpiresAt(new Date(System.currentTimeMillis() + 3600000L)) //One Hour Active
                        .withJWTId(UUID.randomUUID()
                                .toString())
                        .sign(algorithm);
                String username = user.getName();
                Long id = user.getId();
                return new LoginSuccessfulDTO(id, username, jwt);
            }
        }

        throw new RuntimeException("No user with these credentials found.");
    }

    public static  boolean checkPassword (String password, String hashedPassword) {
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

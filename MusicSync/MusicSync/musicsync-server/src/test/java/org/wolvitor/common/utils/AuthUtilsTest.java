package org.wolvitor.common.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Auth.LoginSuccessfulDTO;
import org.wolvitor.dtos.Auth.SignInDTO;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthUtilsTest {

    private static final String SECRET = "test-secret-that-is-long-enough-for-hs256!";

    private final UserRepository userRepository = mock(UserRepository.class);

    @BeforeEach
    void setUp() {
        new AuthUtils(userRepository, SECRET);
    }

    @Test
    void tokenCarriesTheUserId() {
        String token = AuthUtils.createToken(42L);

        assertThat(AuthUtils.verifyAndGetUserId(token)).contains(42L);
        assertThat(AuthUtils.verifyJWT(token)).isTrue();
    }

    @Test
    void invalidTokensAreRejectedWithoutThrowing() {
        assertThat(AuthUtils.verifyAndGetUserId(null)).isEmpty();
        assertThat(AuthUtils.verifyAndGetUserId("")).isEmpty();
        assertThat(AuthUtils.verifyAndGetUserId("not.a.jwt")).isEmpty();
        assertThat(AuthUtils.verifyJWT("garbage")).isFalse();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String forged = JWT.create().withIssuer("MusicSync").withSubject("42")
                .sign(Algorithm.HMAC256("some-other-secret-that-is-long-enough!!"));

        assertThat(AuthUtils.verifyAndGetUserId(forged)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        String expired = JWT.create().withIssuer("MusicSync").withSubject("42")
                .withExpiresAt(new Date(System.currentTimeMillis() - 60_000))
                .sign(Algorithm.HMAC256(SECRET));

        assertThat(AuthUtils.verifyAndGetUserId(expired)).isEmpty();
    }

    // Tokens issued before the user id moved into the subject said
    // "MusicSync User"; they must not authenticate anyone.
    @Test
    void legacyTokenWithoutUserIdIsRejected() {
        String legacy = JWT.create().withIssuer("MusicSync").withSubject("MusicSync User")
                .sign(Algorithm.HMAC256(SECRET));

        assertThat(AuthUtils.verifyAndGetUserId(legacy)).isEmpty();
    }

    @Test
    void tooShortSecretFailsStartup() {
        assertThatThrownBy(() -> new AuthUtils(userRepository, "short"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void loginReturnsATokenForTheMatchingUser() {
        User user = new User(7L, "roe", null, null, AuthUtils.encryptPassword("pw"), true, null, null);
        when(userRepository.findAll()).thenReturn(List.of(user));

        LoginSuccessfulDTO result = AuthUtils.attemptLogin(new SignInDTO("roe", "pw"));

        assertThat(AuthUtils.verifyAndGetUserId(result.getJwt())).contains(7L);
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSame401() {
        User user = new User(7L, "roe", null, null, AuthUtils.encryptPassword("pw"), true, null, null);
        when(userRepository.findAll()).thenReturn(List.of(user));

        assertThatThrownBy(() -> AuthUtils.attemptLogin(new SignInDTO("roe", "wrong")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> AuthUtils.attemptLogin(new SignInDTO("nobody", "pw")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void unapprovedUserGets403() {
        User user = new User(7L, "roe", null, null, AuthUtils.encryptPassword("pw"), false, null, null);
        when(userRepository.findAll()).thenReturn(List.of(user));

        assertThatThrownBy(() -> AuthUtils.attemptLogin(new SignInDTO("roe", "pw")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }
}

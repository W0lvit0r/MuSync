package org.wolvitor.common.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import org.wolvitor.common.auth.RateLimiter;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.common.utils.AuthUtils;
import org.wolvitor.dtos.Auth.NewPasswordDTO;
import org.wolvitor.dtos.Auth.UserCreateDTO;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final InviteTokenService inviteTokenService = mock(InviteTokenService.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private UserService userService;

    @BeforeEach
    void setUp() {
        new AuthUtils(userRepository, "test-secret-that-is-long-enough-for-hs256!");
        userService = new UserService(userRepository, inviteTokenService, new RateLimiter());
        ReflectionTestUtils.setField(userService, "mailSender", mailSender);
        userService.setClock(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private User userWithEmail() {
        User user = new User();
        user.setId(7L);
        user.setEmail("roe@example.invalid");
        user.setLoginCode(AuthUtils.encryptPassword("old"));
        return user;
    }

    /** Requests a reset mail and returns the plain code that was mailed. */
    private String requestCode(User user) {
        when(userRepository.findByEmail("roe@example.invalid")).thenReturn(user);
        assertThat(userService.sendResetMail("roe@example.invalid")).isTrue();
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        String text = mail.getValue().getText();
        return text.substring("Your password reset code is: ".length(), text.indexOf('\n'));
    }

    @Test
    void resetCodeIsStoredHashedWithAnExpiry() {
        User user = userWithEmail();

        String code = requestCode(user);

        assertThat(user.getResetCode()).isNotEqualTo(code);
        assertThat(AuthUtils.checkPassword(code, user.getResetCode())).isTrue();
        assertThat(user.getResetCodeExpiresAt()).isEqualTo(NOW.plus(UserService.RESET_CODE_LIFETIME));
    }

    @Test
    void unknownEmailStillAnswersTrueAndSendsNothing() {
        when(userRepository.findByEmail("nobody@example.invalid")).thenReturn(null);

        assertThat(userService.sendResetMail("nobody@example.invalid")).isTrue();
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void validCodeResetsThePasswordOnce() {
        User user = userWithEmail();
        String code = requestCode(user);

        assertThat(userService.resetPassword(new NewPasswordDTO("new", "new", code, "roe@example.invalid"))).isTrue();
        assertThat(AuthUtils.checkPassword("new", user.getLoginCode())).isTrue();
        assertThat(user.getResetCode()).isNull();
        assertThat(user.getResetCodeExpiresAt()).isNull();

        // the same code can't be used a second time
        assertThat(userService.resetPassword(new NewPasswordDTO("other", "other", code, "roe@example.invalid"))).isFalse();
    }

    @Test
    void expiredCodeIsRejected() {
        User user = userWithEmail();
        String code = requestCode(user);

        userService.setClock(Clock.fixed(NOW.plus(UserService.RESET_CODE_LIFETIME).plusSeconds(1), ZoneOffset.UTC));

        assertThat(userService.resetPassword(new NewPasswordDTO("new", "new", code, "roe@example.invalid"))).isFalse();
        assertThat(AuthUtils.checkPassword("old", user.getLoginCode())).isTrue();
    }

    @Test
    void wrongCodeIsRejected() {
        User user = userWithEmail();
        requestCode(user);

        assertThat(userService.resetPassword(new NewPasswordDTO("new", "new", "wrong", "roe@example.invalid"))).isFalse();
    }

    // Used to throw a NullPointerException (500) when no reset was requested.
    @Test
    void resetWithoutARequestedCodeIsRejectedCleanly() {
        when(userRepository.findByEmail("roe@example.invalid")).thenReturn(userWithEmail());

        assertThat(userService.resetPassword(new NewPasswordDTO("new", "new", "anything", "roe@example.invalid"))).isFalse();
    }

    @Test
    void tooManyResetAttemptsAre429() {
        when(userRepository.findByEmail("roe@example.invalid")).thenReturn(userWithEmail());
        for (int i = 0; i < 10; i++) {
            userService.resetPassword(new NewPasswordDTO("new", "new", "guess" + i, "roe@example.invalid"));
        }

        assertThatThrownBy(() -> userService.resetPassword(new NewPasswordDTO("new", "new", "guess", "roe@example.invalid")))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void signUpWithAnUnusableInviteCodeCreatesNoUser() {
        when(inviteTokenService.useCode("used-code")).thenReturn(false);

        assertThat(userService.saveUser(new UserCreateDTO("roe", "roe@example.invalid", "pw", "used-code", null)).getBody())
                .isFalse();
        verify(userRepository, never()).save(any());
    }

    @Test
    void signUpWithAValidInviteCodeCreatesAnUnapprovedUser() {
        when(inviteTokenService.useCode("fresh-code")).thenReturn(true);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);

        assertThat(userService.saveUser(new UserCreateDTO("roe", "roe@example.invalid", "pw", "fresh-code", null)).getBody())
                .isTrue();
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().isAccepted()).isFalse();
    }
}

package org.wolvitor.common.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.wolvitor.common.auth.RateLimiter;
import org.wolvitor.common.utils.AuthUtils;
import org.wolvitor.dtos.Auth.LoginSuccessfulDTO;
import org.wolvitor.dtos.Auth.SignInDTO;

import java.time.Duration;
import java.util.Locale;

@RestController
@RequestMapping("api/login/")
@Validated
public class LoginController {

    // After 10 failed attempts for one user name within 15 minutes, further
    // attempts for that name are refused until the window has passed.
    static final int MAX_FAILED_ATTEMPTS = 10;
    static final Duration FAILED_ATTEMPT_WINDOW = Duration.ofMinutes(15);

    private final RateLimiter rateLimiter;

    public LoginController(RateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/attemptLogin")
    public ResponseEntity<LoginSuccessfulDTO> userLogin(@RequestBody SignInDTO signInDTO) {
        String key = "login:" + (signInDTO == null || signInDTO.getUserName() == null
                ? "" : signInDTO.getUserName().trim().toLowerCase(Locale.ROOT));

        if (!rateLimiter.isAllowed(key, MAX_FAILED_ATTEMPTS, FAILED_ATTEMPT_WINDOW)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed logins. Try again later.");
        }

        try {
            LoginSuccessfulDTO result = AuthUtils.attemptLogin(signInDTO);
            rateLimiter.reset(key);
            return ResponseEntity.ok().body(result);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                rateLimiter.record(key);
            }
            throw e;
        }
    }
}

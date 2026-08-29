package org.wolvitor.common.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.dtos.Auth.LoginSuccessfulDTO;
import org.wolvitor.dtos.Auth.SignInDTO;
import org.wolvitor.common.utils.AuthUtils;

@RestController
@RequestMapping("api/login/")
@Validated
public class LoginController {

    @PostMapping("/attemptLogin")
    public ResponseEntity<LoginSuccessfulDTO> userLogin(@RequestBody SignInDTO signInDTO) {
        return ResponseEntity.ok().body(AuthUtils.attemptLogin(signInDTO));
    }
}

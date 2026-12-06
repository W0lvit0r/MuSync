package org.wolvitor.common.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.Auth.NewPasswordDTO;
import org.wolvitor.dtos.Auth.UserCreateDTO;
import org.wolvitor.dtos.common.UserSummaryDTO;
import org.wolvitor.common.services.UserService;
import org.wolvitor.common.utils.UserMapper;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("api/users/")
@RequiredArgsConstructor
@Validated
public class UserController {

    private final UserService userService;

    @GetMapping("/")
    public ResponseEntity<List<UserSummaryDTO>> getAllUsers(){
        List<UserSummaryDTO> users = userService.getAllUsers().stream()
                .map(UserMapper::toDto)
                .collect(Collectors.toList());
        return ResponseEntity.ok().body(users);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserSummaryDTO> getUserById(@PathVariable("id") Integer id)
    {
        return ResponseEntity.ok().body(UserMapper.toDto(userService.getUserById(id)));
    }

    @PostMapping("/create")
    public ResponseEntity<Boolean> saveUser(@RequestBody UserCreateDTO dto)
    {
        return userService.saveUser(dto);
    }

    @GetMapping("/passwordReset/{email}")
    public ResponseEntity<Boolean> emailReset(@PathVariable(value = "email") String email) {
        return ResponseEntity.ok().body(userService.sendResetMail(email));
    }

    @PostMapping("/passwordReset")
    public ResponseEntity<Boolean> reset(@RequestBody NewPasswordDTO dto) {
        return ResponseEntity.ok().body(userService.resetPassword(dto));
    }
}

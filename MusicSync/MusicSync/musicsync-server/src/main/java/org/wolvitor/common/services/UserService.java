package org.wolvitor.common.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.wolvitor.dtos.Auth.NewPasswordDTO;
import org.wolvitor.dtos.Auth.UserCreateDTO;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.wolvitor.common.utils.AuthUtils.encryptPassword;

@Service
@RequiredArgsConstructor
public class UserService {

    @Autowired
    private final UserRepository userRepository;

    @Autowired
    private final InviteTokenService inviteTokenService;

    @Autowired
    private JavaMailSender mailSender;

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(long id){
        Optional<User> optionalUser = this.userRepository.findById(id);
        return optionalUser.orElse(null);
    }

    public ResponseEntity<Boolean> saveUser (UserCreateDTO user){
        //Check Code first
        if(!useInviteCode(user.getInviteCode())) {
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

    private boolean useInviteCode(String inviteCode) {
        return inviteTokenService.useCode(inviteCode);
    }

    public boolean sendResetMail(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            return false;
        }
        String resetCode = UUID.randomUUID().toString();
        user.setResetCode(resetCode);
        userRepository.save(user);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("Password Reset");
        message.setText("Your password reset code is: " + resetCode);
        message.setFrom("noreply@potioncraft.info");

        mailSender.send(message);
        return true;
    }

    public boolean resetPassword(NewPasswordDTO dto) {
        User user = userRepository.findByEmail(dto.getEmail());
        if (user == null || !user.getResetCode().equals(dto.getCode())) {
            //TODO: FEHLERMELDUNG ANPASSEN
            return false;
        }
        if (!dto.getNewPassword().equals(dto.getConfirmedPassword())) {
            //TODO: FEHLERMELDUNG ANPASSEN
            return false;
        }
        user.setLoginCode(encryptPassword(dto.getNewPassword()));
        user.setResetCode(null);
        userRepository.save(user);
        return true;
    }
}

package org.wolvitor.dtos.Auth;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class NewPasswordDTO {

    private String newPassword;

    private String confirmedPassword;

    private String code;

    private String email;

}

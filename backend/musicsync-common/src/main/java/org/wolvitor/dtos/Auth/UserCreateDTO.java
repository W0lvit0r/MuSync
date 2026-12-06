package org.wolvitor.dtos.Auth;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UserCreateDTO {
    private String name;

    private String email;

    private String loginCode;

    private String inviteCode;

    private List<Long> campaignIds;
}

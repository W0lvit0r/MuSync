package org.wolvitor.common.utils;

import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.common.UserSummaryDTO;

// Keeps User's HTTP-facing shape to id/name. Serializing the raw User
// entity (as UserController used to) recurses forever: User.campaigns is
// a bidirectional @ManyToMany with Campaign.users/owner/coOwners, and
// neither entity breaks the cycle for Jackson (no @JsonIgnore etc.) - any
// user who belongs to a campaign 500s the endpoint. It also leaked
// loginCode/resetCode/email to anyone with a valid JWT, since this
// codebase's JwtInterceptor only checks token validity, not identity.
public class UserMapper {

    private UserMapper() {
    }

    public static UserSummaryDTO toDto(User entity) {
        if (entity == null) {
            return null;
        }
        return new UserSummaryDTO(entity.getId(), entity.getName());
    }
}

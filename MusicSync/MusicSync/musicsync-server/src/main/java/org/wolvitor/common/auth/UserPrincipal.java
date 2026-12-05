package org.wolvitor.common.auth;

import java.security.Principal;
import java.util.Optional;

/** The authenticated user of a WebSocket session; its name is the user id. */
public record UserPrincipal(Long userId) implements Principal {

    @Override
    public String getName() {
        return String.valueOf(userId);
    }

    public static Optional<Long> idOf(Principal principal) {
        if (principal instanceof UserPrincipal user) {
            return Optional.of(user.userId());
        }
        return Optional.empty();
    }
}

package org.wolvitor.common.auth;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.AuthUtils;

import java.security.Principal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Authenticates STOMP sessions the same way the REST API does:
 * <ul>
 *   <li>CONNECT must carry {@code Authorization: Bearer <jwt>}; the user id from
 *       the token becomes the session's principal;</li>
 *   <li>SUBSCRIBE and SEND are only allowed on campaign destinations
 *       ({@code /topic/campaign/{id}/...}, {@code /app/campaign/{id}/...}) of
 *       campaigns the user is a member of. Everything else is refused.</li>
 * </ul>
 */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private static final Pattern CAMPAIGN_DESTINATION =
            Pattern.compile("^/(?:topic|app)/campaign/(\\d+)(?:/.*)?$");

    private final CampaignRepository campaignRepository;

    public WebSocketAuthInterceptor(CampaignRepository campaignRepository) {
        this.campaignRepository = campaignRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // heartbeats and other non-STOMP frames
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command) || StompCommand.STOMP.equals(command)) {
            accessor.setUser(authenticate(accessor));
        } else if (StompCommand.SUBSCRIBE.equals(command) || StompCommand.SEND.equals(command)) {
            authorize(accessor);
        }
        return message;
    }

    private Principal authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessageDeliveryException("Missing bearer token.");
        }
        Optional<Long> userId = AuthUtils.verifyAndGetUserId(header.substring(7));
        if (userId.isEmpty()) {
            throw new MessageDeliveryException("Invalid or expired token.");
        }
        return new UserPrincipal(userId.get());
    }

    private void authorize(StompHeaderAccessor accessor) {
        Long userId = UserPrincipal.idOf(accessor.getUser())
                .orElseThrow(() -> new MessageDeliveryException("Not authenticated."));

        String destination = accessor.getDestination();
        Matcher matcher = destination == null ? null : CAMPAIGN_DESTINATION.matcher(destination);
        if (matcher == null || !matcher.matches()) {
            throw new MessageDeliveryException("Destination not allowed.");
        }

        long campaignId;
        try {
            campaignId = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException e) {
            throw new MessageDeliveryException("Destination not allowed.");
        }
        if (!campaignRepository.isMember(campaignId, userId)) {
            throw new MessageDeliveryException("Not a member of this campaign.");
        }
    }
}

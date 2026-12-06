package org.wolvitor.common.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.common.utils.AuthUtils;

import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WebSocketAuthInterceptorTest {

    private final CampaignRepository campaignRepository = mock(CampaignRepository.class);
    private final WebSocketAuthInterceptor interceptor = new WebSocketAuthInterceptor(campaignRepository);
    private final MessageChannel channel = mock(MessageChannel.class);

    @BeforeEach
    void setUp() {
        new AuthUtils(mock(UserRepository.class), "test-secret-that-is-long-enough-for-hs256!");
    }

    private static Message<byte[]> frame(StompCommand command, String token, String destination, Principal user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (token != null) {
            accessor.addNativeHeader("Authorization", "Bearer " + token);
        }
        if (destination != null) {
            accessor.setDestination(destination);
        }
        accessor.setUser(user);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void connectWithoutTokenIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, null, null, null), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void connectWithInvalidTokenIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, "garbage", null, null), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void connectWithValidTokenSetsTheUser() {
        Message<?> result = interceptor.preSend(frame(StompCommand.CONNECT, AuthUtils.createToken(5L), null, null), channel);

        Principal user = StompHeaderAccessor.wrap(result).getUser();
        assertThat(UserPrincipal.idOf(user)).contains(5L);
    }

    @Test
    void memberMaySubscribeToTheirCampaign() {
        when(campaignRepository.isMember(3L, 5L)).thenReturn(true);

        interceptor.preSend(frame(StompCommand.SUBSCRIBE, null, "/topic/campaign/3/music", new UserPrincipal(5L)), channel);
    }

    @Test
    void nonMemberMayNotSubscribe() {
        when(campaignRepository.isMember(3L, 5L)).thenReturn(false);

        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, null, "/topic/campaign/3/music", new UserPrincipal(5L)), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void nonMemberMayNotSendToACampaign() {
        when(campaignRepository.isMember(3L, 5L)).thenReturn(false);

        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SEND, null, "/app/campaign/3/music", new UserPrincipal(5L)), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void unauthenticatedSessionMayNotSubscribe() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, null, "/topic/campaign/3/music", null), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void destinationsOutsideCampaignsAreRefused() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, null, "/topic/everything", new UserPrincipal(5L)), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }
}

package org.wolvitor.Presence.services;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PresenceServiceTest {

    private final PresenceService presenceService = new PresenceService();

    @Test
    void newCampaignHasNoOnlineUsers() {
        assertThat(presenceService.onlineUserIds(1L)).isEmpty();
    }

    @Test
    void joinAddsUserToCampaignOnlineList() {
        presenceService.join("session-1", 1L, 5L);

        assertThat(presenceService.onlineUserIds(1L)).containsExactly(5L);
    }

    @Test
    void joinIsIdempotentForTheSameSession() {
        presenceService.join("session-1", 1L, 5L);
        presenceService.join("session-1", 1L, 5L);

        assertThat(presenceService.onlineUserIds(1L)).containsExactly(5L);
    }

    @Test
    void secondSessionForSameUserDoesNotDuplicateThem() {
        presenceService.join("session-1", 1L, 5L);
        presenceService.join("session-2", 1L, 5L);

        assertThat(presenceService.onlineUserIds(1L)).containsExactly(5L);
    }

    @Test
    void leaveRemovesUserWhenTheirOnlySessionCloses() {
        presenceService.join("session-1", 1L, 5L);

        Long campaignId = presenceService.leave("session-1");

        assertThat(campaignId).isEqualTo(1L);
        assertThat(presenceService.onlineUserIds(1L)).isEmpty();
    }

    @Test
    void leaveKeepsUserOnlineIfAnotherSessionRemainsOpen() {
        presenceService.join("session-1", 1L, 5L);
        presenceService.join("session-2", 1L, 5L);

        presenceService.leave("session-1");

        assertThat(presenceService.onlineUserIds(1L)).containsExactly(5L);
    }

    @Test
    void leaveOfUnknownSessionReturnsNullAndDoesNothing() {
        Long campaignId = presenceService.leave("never-joined");

        assertThat(campaignId).isNull();
    }

    @Test
    void rejoiningUnderADifferentCampaignMovesTheSession() {
        presenceService.join("session-1", 1L, 5L);

        presenceService.join("session-1", 2L, 5L);

        assertThat(presenceService.onlineUserIds(1L)).isEmpty();
        assertThat(presenceService.onlineUserIds(2L)).containsExactly(5L);
    }

    @Test
    void differentCampaignsTrackSeparateOnlineLists() {
        presenceService.join("session-1", 1L, 5L);
        presenceService.join("session-2", 2L, 6L);

        assertThat(presenceService.onlineUserIds(1L)).containsExactly(5L);
        assertThat(presenceService.onlineUserIds(2L)).containsExactly(6L);
    }
}

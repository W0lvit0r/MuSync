package org.wolvitor.common.utils;

import org.junit.jupiter.api.Test;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class CampaignAuthUtilsTest {

    @Test
    void ownerIsDungeonMaster() {
        User owner = new User(99L, "DM", "dm@example.invalid", null, null, true, null, null);
        Campaign campaign = new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);

        assertThat(CampaignAuthUtils.isDungeonMaster(campaign, 99L)).isTrue();
    }

    @Test
    void nonOwnerIsNotDungeonMaster() {
        User owner = new User(99L, "DM", "dm@example.invalid", null, null, true, null, null);
        Campaign campaign = new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);

        assertThat(CampaignAuthUtils.isDungeonMaster(campaign, 5L)).isFalse();
    }

    @Test
    void coOwnerIsNotDungeonMaster() {
        User owner = new User(99L, "DM", "dm@example.invalid", null, null, true, null, null);
        User coOwner = new User(5L, "Co-DM", "codm@example.invalid", null, null, true, null, null);
        Campaign campaign = new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.singletonList(coOwner), null);

        assertThat(CampaignAuthUtils.isDungeonMaster(campaign, 5L)).isFalse();
    }

    @Test
    void nullCampaignIsNotDungeonMaster() {
        assertThat(CampaignAuthUtils.isDungeonMaster(null, 5L)).isFalse();
    }
}

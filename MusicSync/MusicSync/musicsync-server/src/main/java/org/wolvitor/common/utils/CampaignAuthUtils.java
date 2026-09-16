package org.wolvitor.common.utils;

import org.wolvitor.common.entitites.Campaign;

import java.util.Objects;

public class CampaignAuthUtils {

    private CampaignAuthUtils() {
    }

    public static boolean isDungeonMaster(Campaign campaign, Long userId) {
        return campaign != null
                && campaign.getOwner() != null
                && campaign.getOwner().getId() != null
                && campaign.getOwner().getId().equals(userId);
    }

    // Membership, not DM-ship: the campaign's `users` list, same rule as
    // CampaignService.isUserInCampaign. The owner is always in that list too,
    // so a DM passes this check as well.
    public static boolean isMember(Campaign campaign, Long userId) {
        return campaign != null
                && campaign.getUsers() != null
                && campaign.getUsers().stream()
                        .anyMatch(user -> user != null && Objects.equals(user.getId(), userId));
    }
}

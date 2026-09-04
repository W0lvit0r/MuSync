package org.wolvitor.common.utils;

import org.wolvitor.common.entitites.Campaign;

public class CampaignAuthUtils {

    private CampaignAuthUtils() {
    }

    public static boolean isDungeonMaster(Campaign campaign, Long userId) {
        return campaign != null
                && campaign.getOwner() != null
                && campaign.getOwner().getId() != null
                && campaign.getOwner().getId().equals(userId);
    }
}

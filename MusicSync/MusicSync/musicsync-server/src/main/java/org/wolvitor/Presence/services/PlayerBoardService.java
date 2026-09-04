package org.wolvitor.Presence.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Presence.OnlinePlayerDTO;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PlayerBoardService {

    private final PresenceService presenceService;
    private final UserRepository userRepository;
    private final CampaignRepository campaignRepository;

    public List<OnlinePlayerDTO> getOnlinePlayers(Long campaignId) {
        List<Long> onlineUserIds = presenceService.onlineUserIds(campaignId);
        if (onlineUserIds.isEmpty()) {
            return List.of();
        }

        Campaign campaign = campaignRepository.findById(campaignId).orElse(null);

        return onlineUserIds.stream()
                .map(userRepository::findById)
                .flatMap(Optional::stream)
                .map(user -> toDto(user, campaign))
                .toList();
    }

    private OnlinePlayerDTO toDto(User user, Campaign campaign) {
        return new OnlinePlayerDTO(user.getId(), user.getName(), CampaignAuthUtils.isDungeonMaster(campaign, user.getId()));
    }
}

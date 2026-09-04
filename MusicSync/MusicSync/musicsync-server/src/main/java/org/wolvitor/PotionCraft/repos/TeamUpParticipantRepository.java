package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.TeamUpParticipant;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamUpParticipantRepository extends JpaRepository<TeamUpParticipant, Long> {
    List<TeamUpParticipant> findByTeamUpSessionId(Long teamUpSessionId);
    Optional<TeamUpParticipant> findByTeamUpSessionIdAndUserId(Long teamUpSessionId, Long userId);
    Optional<TeamUpParticipant> findByCampaignIdAndUserId(Long campaignId, Long userId);
}

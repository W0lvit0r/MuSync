package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.TeamUpSession;

import java.util.Optional;

@Repository
public interface TeamUpSessionRepository extends JpaRepository<TeamUpSession, Long> {
    Optional<TeamUpSession> findByIdAndCampaignId(Long id, Long campaignId);
}

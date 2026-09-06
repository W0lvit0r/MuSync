package org.wolvitor.Scheduling.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Scheduling.entities.DMStrikeout;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DMStrikeoutRepository extends JpaRepository<DMStrikeout, Long> {
    List<DMStrikeout> findByCampaignId(Long campaignId);
    Optional<DMStrikeout> findByCampaignIdAndDate(Long campaignId, LocalDate date);
}

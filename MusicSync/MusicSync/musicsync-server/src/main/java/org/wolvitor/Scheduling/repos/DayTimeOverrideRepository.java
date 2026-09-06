package org.wolvitor.Scheduling.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Scheduling.entities.DayTimeOverride;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DayTimeOverrideRepository extends JpaRepository<DayTimeOverride, Long> {
    List<DayTimeOverride> findByCampaignIdAndPlayerUserId(Long campaignId, Long playerUserId);
    List<DayTimeOverride> findByCampaignIdAndPlayerUserIdIn(Long campaignId, Collection<Long> playerUserIds);
    Optional<DayTimeOverride> findByCampaignIdAndPlayerUserIdAndDate(Long campaignId, Long playerUserId, LocalDate date);
    void deleteByCampaignIdAndPlayerUserIdAndDate(Long campaignId, Long playerUserId, LocalDate date);
}

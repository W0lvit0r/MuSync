package org.wolvitor.Scheduling.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Scheduling.entities.DayAvailability;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DayAvailabilityRepository extends JpaRepository<DayAvailability, Long> {
    List<DayAvailability> findByCampaignIdAndPlayerUserId(Long campaignId, Long playerUserId);
    List<DayAvailability> findByCampaignIdAndPlayerUserIdIn(Long campaignId, Collection<Long> playerUserIds);
    Optional<DayAvailability> findByCampaignIdAndPlayerUserIdAndDate(Long campaignId, Long playerUserId, LocalDate date);
}

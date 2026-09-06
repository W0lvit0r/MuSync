package org.wolvitor.Scheduling.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Scheduling.entities.WeekdayRule;

import java.time.DayOfWeek;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface WeekdayRuleRepository extends JpaRepository<WeekdayRule, Long> {
    List<WeekdayRule> findByCampaignIdAndPlayerUserId(Long campaignId, Long playerUserId);
    List<WeekdayRule> findByCampaignIdAndPlayerUserIdIn(Long campaignId, Collection<Long> playerUserIds);
    Optional<WeekdayRule> findByCampaignIdAndPlayerUserIdAndDayOfWeek(Long campaignId, Long playerUserId, DayOfWeek dayOfWeek);
}

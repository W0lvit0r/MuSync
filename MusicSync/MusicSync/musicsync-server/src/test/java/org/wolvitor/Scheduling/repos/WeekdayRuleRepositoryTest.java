package org.wolvitor.Scheduling.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Scheduling.entities.WeekdayRule;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class WeekdayRuleRepositoryTest {

    @Autowired
    private WeekdayRuleRepository weekdayRuleRepository;

    @Test
    void findsRulesForACampaignAndPlayer() {
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 5L, DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(23, 0), false));
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 5L, DayOfWeek.TUESDAY, null, null, true));
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 6L, DayOfWeek.MONDAY, LocalTime.of(18, 0), LocalTime.of(22, 0), false));

        assertThat(weekdayRuleRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).hasSize(2);
    }

    @Test
    void findsRulesForSeveralPlayersAtOnce() {
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 5L, DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(23, 0), false));
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 6L, DayOfWeek.MONDAY, LocalTime.of(18, 0), LocalTime.of(22, 0), false));
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 7L, DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0), false));

        assertThat(weekdayRuleRepository.findByCampaignIdAndPlayerUserIdIn(1L, List.of(5L, 6L))).hasSize(2);
    }

    @Test
    void findsOneEntryByWeekday() {
        weekdayRuleRepository.save(new WeekdayRule(null, 1L, 5L, DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(23, 0), false));

        Optional<WeekdayRule> found =
                weekdayRuleRepository.findByCampaignIdAndPlayerUserIdAndDayOfWeek(1L, 5L, DayOfWeek.MONDAY);
        Optional<WeekdayRule> wrongDay =
                weekdayRuleRepository.findByCampaignIdAndPlayerUserIdAndDayOfWeek(1L, 5L, DayOfWeek.TUESDAY);

        assertThat(found).isPresent();
        assertThat(wrongDay).isEmpty();
    }
}

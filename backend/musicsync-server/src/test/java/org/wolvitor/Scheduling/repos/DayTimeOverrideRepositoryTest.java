package org.wolvitor.Scheduling.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Scheduling.entities.DayTimeOverride;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DayTimeOverrideRepositoryTest {

    @Autowired
    private DayTimeOverrideRepository dayTimeOverrideRepository;

    @Test
    void findsAnOverrideByDate() {
        dayTimeOverrideRepository.save(
                new DayTimeOverride(null, 1L, 5L, LocalDate.of(2026, 9, 9), LocalTime.of(17, 0), LocalTime.of(23, 0)));

        Optional<DayTimeOverride> found =
                dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 9));
        Optional<DayTimeOverride> wrongDate =
                dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 10));

        assertThat(found).isPresent();
        assertThat(wrongDate).isEmpty();
    }

    @Test
    void deletesAnOverrideByDate() {
        dayTimeOverrideRepository.save(
                new DayTimeOverride(null, 1L, 5L, LocalDate.of(2026, 9, 9), LocalTime.of(17, 0), LocalTime.of(23, 0)));

        dayTimeOverrideRepository.deleteByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 9));

        assertThat(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 9)))
                .isEmpty();
    }
}

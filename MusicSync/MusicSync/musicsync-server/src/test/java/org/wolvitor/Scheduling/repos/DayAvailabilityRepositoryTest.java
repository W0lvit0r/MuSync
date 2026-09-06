package org.wolvitor.Scheduling.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Scheduling.entities.DayAvailability;
import org.wolvitor.enums.AvailabilityColor;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DayAvailabilityRepositoryTest {

    @Autowired
    private DayAvailabilityRepository dayAvailabilityRepository;

    @Test
    void findsAvailabilityForACampaignAndPlayer() {
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 5L, LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN));
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 5L, LocalDate.of(2026, 9, 8), AvailabilityColor.RED));
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 6L, LocalDate.of(2026, 9, 7), AvailabilityColor.YELLOW));
        dayAvailabilityRepository.save(new DayAvailability(null, 2L, 5L, LocalDate.of(2026, 9, 7), AvailabilityColor.RED));

        assertThat(dayAvailabilityRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).hasSize(2);
    }

    @Test
    void findsAvailabilityForSeveralPlayersAtOnce() {
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 5L, LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN));
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 6L, LocalDate.of(2026, 9, 7), AvailabilityColor.YELLOW));
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 7L, LocalDate.of(2026, 9, 7), AvailabilityColor.RED));

        assertThat(dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdIn(1L, List.of(5L, 6L))).hasSize(2);
    }

    @Test
    void findsOneEntryByDate() {
        dayAvailabilityRepository.save(new DayAvailability(null, 1L, 5L, LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN));

        Optional<DayAvailability> found =
                dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 7));
        Optional<DayAvailability> wrongDate =
                dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 8));

        assertThat(found).isPresent();
        assertThat(wrongDate).isEmpty();
    }
}

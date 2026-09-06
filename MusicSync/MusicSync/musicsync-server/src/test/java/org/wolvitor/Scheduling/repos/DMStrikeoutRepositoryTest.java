package org.wolvitor.Scheduling.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Scheduling.entities.DMStrikeout;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DMStrikeoutRepositoryTest {

    @Autowired
    private DMStrikeoutRepository dmStrikeoutRepository;

    @Test
    void findsAllStrikeoutsForACampaign() {
        dmStrikeoutRepository.save(new DMStrikeout(null, 1L, LocalDate.of(2026, 9, 10)));
        dmStrikeoutRepository.save(new DMStrikeout(null, 1L, LocalDate.of(2026, 9, 11)));
        dmStrikeoutRepository.save(new DMStrikeout(null, 2L, LocalDate.of(2026, 9, 10)));

        assertThat(dmStrikeoutRepository.findByCampaignId(1L)).hasSize(2);
    }

    @Test
    void findsOneStrikeoutByDate() {
        dmStrikeoutRepository.save(new DMStrikeout(null, 1L, LocalDate.of(2026, 9, 10)));

        Optional<DMStrikeout> found = dmStrikeoutRepository.findByCampaignIdAndDate(1L, LocalDate.of(2026, 9, 10));
        Optional<DMStrikeout> wrongDate = dmStrikeoutRepository.findByCampaignIdAndDate(1L, LocalDate.of(2026, 9, 11));

        assertThat(found).isPresent();
        assertThat(wrongDate).isEmpty();
    }
}

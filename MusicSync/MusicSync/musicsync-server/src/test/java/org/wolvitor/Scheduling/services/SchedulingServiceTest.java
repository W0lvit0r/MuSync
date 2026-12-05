package org.wolvitor.Scheduling.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Scheduling.entities.DMStrikeout;
import org.wolvitor.Scheduling.entities.DayAvailability;
import org.wolvitor.Scheduling.entities.DayTimeOverride;
import org.wolvitor.Scheduling.entities.WeekdayRule;
import org.wolvitor.Scheduling.repos.DMStrikeoutRepository;
import org.wolvitor.Scheduling.repos.DayAvailabilityRepository;
import org.wolvitor.Scheduling.repos.DayTimeOverrideRepository;
import org.wolvitor.Scheduling.repos.WeekdayRuleRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Scheduling.DayColorDTO;
import org.wolvitor.dtos.Scheduling.DayOverrideDTO;
import org.wolvitor.dtos.Scheduling.PossibleSessionWindowDTO;
import org.wolvitor.dtos.Scheduling.SchedulingSheetDTO;
import org.wolvitor.dtos.Scheduling.StrikeoutToggleRequestDTO;
import org.wolvitor.dtos.Scheduling.UpsertSchedulingSheetRequestDTO;
import org.wolvitor.dtos.Scheduling.WeekdayRuleDTO;
import org.wolvitor.enums.AvailabilityColor;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SchedulingServiceTest {

    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private DayAvailabilityRepository dayAvailabilityRepository;
    @Mock
    private WeekdayRuleRepository weekdayRuleRepository;
    @Mock
    private DayTimeOverrideRepository dayTimeOverrideRepository;
    @Mock
    private DMStrikeoutRepository dmStrikeoutRepository;

    private SchedulingService service() {
        return new SchedulingService(
                campaignRepository, dayAvailabilityRepository, weekdayRuleRepository,
                dayTimeOverrideRepository, dmStrikeoutRepository);
    }

    private Campaign campaignWithOwnerAndPlayer(long ownerId, long playerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        User player = new User(playerId, "Player", "player@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", List.of(player), owner, Collections.emptyList(), null);
    }

    // --- getSheet ---

    @Test
    void getSheetCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().getSheet(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSheetReturnsSparseSavedEntriesOnly() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of(
                new DayAvailability(10L, 1L, 5L, LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN)));
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of(
                new WeekdayRule(20L, 1L, 5L, DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(23, 0), false)));
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());

        ResponseEntity<?> response = service().getSheet(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SchedulingSheetDTO body = (SchedulingSheetDTO) response.getBody();
        assertThat(body.getDayColors()).hasSize(1);
        assertThat(body.getDayColors().get(0).getColor()).isEqualTo(AvailabilityColor.GREEN);
        assertThat(body.getWeekdayRules()).hasSize(1);
        assertThat(body.getDayOverrides()).isEmpty();
    }

    // --- upsertSheet ---

    @Test
    void upsertSheetCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().upsertSheet(1L, 5L, new UpsertSchedulingSheetRequestDTO(null, null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void upsertSheetDuplicateDateInDayColorsIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                List.of(new DayColorDTO(LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN),
                        new DayColorDTO(LocalDate.of(2026, 9, 7), AvailabilityColor.RED)),
                null, null);

        ResponseEntity<?> response = service().upsertSheet(1L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(dayAvailabilityRepository, never()).save(any());
    }

    @Test
    void upsertSheetWeekdayRuleMissingTimesWhenNotAllDayIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                null, List.of(new WeekdayRuleDTO(DayOfWeek.MONDAY, null, null, false)), null);

        ResponseEntity<?> response = service().upsertSheet(1L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void upsertSheetWeekdayRuleStartAfterEndIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                null, List.of(new WeekdayRuleDTO(DayOfWeek.MONDAY, LocalTime.of(20, 0), LocalTime.of(10, 0), false)), null);

        ResponseEntity<?> response = service().upsertSheet(1L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void upsertSheetDayOverrideWithOnlyOneTimeIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                null, null, List.of(new DayOverrideDTO(LocalDate.of(2026, 9, 9), LocalTime.of(17, 0), null)));

        ResponseEntity<?> response = service().upsertSheet(1L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void upsertSheetSavesAllThreeCategoriesAndReturnsRefreshedSheet() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdAndDate(eq(1L), eq(5L), any())).thenReturn(Optional.empty());
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserIdAndDayOfWeek(eq(1L), eq(5L), any())).thenReturn(Optional.empty());
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdAndDate(eq(1L), eq(5L), any())).thenReturn(Optional.empty());
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());

        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                List.of(new DayColorDTO(LocalDate.of(2026, 9, 7), AvailabilityColor.GREEN)),
                List.of(new WeekdayRuleDTO(DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(23, 0), false)),
                List.of(new DayOverrideDTO(LocalDate.of(2026, 9, 9), LocalTime.of(17, 0), LocalTime.of(22, 0))));

        ResponseEntity<?> response = service().upsertSheet(1L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(dayAvailabilityRepository).save(any(DayAvailability.class));
        verify(weekdayRuleRepository).save(any(WeekdayRule.class));
        verify(dayTimeOverrideRepository).save(any(DayTimeOverride.class));
    }

    @Test
    void upsertSheetAllDayWeekdayRuleClearsStoredTimes() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserIdAndDayOfWeek(1L, 5L, DayOfWeek.MONDAY))
                .thenReturn(Optional.empty());
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());

        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                null, List.of(new WeekdayRuleDTO(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0), true)), null);

        service().upsertSheet(1L, 5L, request);

        ArgumentCaptor<WeekdayRule> captor = ArgumentCaptor.forClass(WeekdayRule.class);
        verify(weekdayRuleRepository).save(captor.capture());
        assertThat(captor.getValue().isAllDay()).isTrue();
        assertThat(captor.getValue().getStartTime()).isNull();
        assertThat(captor.getValue().getEndTime()).isNull();
    }

    @Test
    void upsertSheetEmptyOverrideTimesClearsTheOverride() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());

        UpsertSchedulingSheetRequestDTO request = new UpsertSchedulingSheetRequestDTO(
                null, null, List.of(new DayOverrideDTO(LocalDate.of(2026, 9, 9), null, null)));

        service().upsertSheet(1L, 5L, request);

        verify(dayTimeOverrideRepository).deleteByCampaignIdAndPlayerUserIdAndDate(1L, 5L, LocalDate.of(2026, 9, 9));
        verify(dayTimeOverrideRepository, never()).save(any());
    }

    // --- getStrikeouts / toggleStrikeout ---

    @Test
    void getStrikeoutsCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        assertThat(service().getStrikeouts(1L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getStrikeoutsReturnsSortedDates() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        when(dmStrikeoutRepository.findByCampaignId(1L)).thenReturn(List.of(
                new DMStrikeout(1L, 1L, LocalDate.of(2026, 9, 12)),
                new DMStrikeout(2L, 1L, LocalDate.of(2026, 9, 10))));

        @SuppressWarnings("unchecked")
        List<LocalDate> body = (List<LocalDate>) service().getStrikeouts(1L).getBody();

        assertThat(body).containsExactly(LocalDate.of(2026, 9, 10), LocalDate.of(2026, 9, 12));
    }

    @Test
    void toggleStrikeoutByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));

        ResponseEntity<?> response = service().toggleStrikeout(1L, 5L, new StrikeoutToggleRequestDTO(LocalDate.of(2026, 9, 10)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void toggleStrikeoutMissingDateIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));

        ResponseEntity<?> response = service().toggleStrikeout(1L, 99L, new StrikeoutToggleRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void toggleStrikeoutAddsWhenAbsent() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        when(dmStrikeoutRepository.findByCampaignIdAndDate(1L, LocalDate.of(2026, 9, 10))).thenReturn(Optional.empty());
        when(dmStrikeoutRepository.findByCampaignId(1L)).thenReturn(List.of(new DMStrikeout(1L, 1L, LocalDate.of(2026, 9, 10))));

        service().toggleStrikeout(1L, 99L, new StrikeoutToggleRequestDTO(LocalDate.of(2026, 9, 10)));

        verify(dmStrikeoutRepository).save(any(DMStrikeout.class));
        verify(dmStrikeoutRepository, never()).delete(any());
    }

    @Test
    void toggleStrikeoutRemovesWhenPresent() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));
        DMStrikeout existing = new DMStrikeout(1L, 1L, LocalDate.of(2026, 9, 10));
        when(dmStrikeoutRepository.findByCampaignIdAndDate(1L, LocalDate.of(2026, 9, 10))).thenReturn(Optional.of(existing));
        when(dmStrikeoutRepository.findByCampaignId(1L)).thenReturn(List.of());

        service().toggleStrikeout(1L, 99L, new StrikeoutToggleRequestDTO(LocalDate.of(2026, 9, 10)));

        verify(dmStrikeoutRepository).delete(existing);
        verify(dmStrikeoutRepository, never()).save(any());
    }

    // --- getPossibleDates ---

    @Test
    void getPossibleDatesByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));

        ResponseEntity<?> response = service().getPossibleDates(1L, 5L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getPossibleDatesRejectsPlayerIdNotInCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwnerAndPlayer(99L, 5L)));

        ResponseEntity<?> response = service().getPossibleDates(1L, 99L, List.of(1234L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getPossibleDatesExcludesStruckOutDayEvenWhenBothPlayersAreGreen() {
        Campaign campaign = campaignWithOwnerAndPlayer(99L, 5L);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign));
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        // find a Monday-ish date inside the horizon that's easy to reason about isn't required;
        // just strike out the first day of the horizon and confirm it's excluded.
        when(dmStrikeoutRepository.findByCampaignId(1L)).thenReturn(List.of(new DMStrikeout(1L, 1L, monthStart)));
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdIn(eq(1L), any())).thenReturn(List.of(
                new DayAvailability(1L, 1L, 5L, monthStart, AvailabilityColor.GREEN)));
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserIdIn(eq(1L), any())).thenReturn(List.of());
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdIn(eq(1L), any())).thenReturn(List.of());

        @SuppressWarnings("unchecked")
        List<PossibleSessionWindowDTO> body =
                (List<PossibleSessionWindowDTO>) service().getPossibleDates(1L, 99L, List.of(5L)).getBody();

        assertThat(body).noneMatch(window -> window.getDate().equals(monthStart));
    }

    @Test
    void getPossibleDatesIncludesOverlappingWindowForConsideredPlayers() {
        Campaign campaign = campaignWithOwnerAndPlayer(99L, 5L);
        campaign.setUsers(List.of(
                new User(5L, "A", "a@example.invalid", null, null, true, null, null),
                new User(6L, "B", "b@example.invalid", null, null, true, null, null)));
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign));
        LocalDate day = LocalDate.now().withDayOfMonth(1);
        when(dmStrikeoutRepository.findByCampaignId(1L)).thenReturn(List.of());
        when(dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdIn(eq(1L), any())).thenReturn(List.of(
                new DayAvailability(1L, 1L, 5L, day, AvailabilityColor.GREEN),
                new DayAvailability(2L, 1L, 6L, day, AvailabilityColor.YELLOW)));
        when(weekdayRuleRepository.findByCampaignIdAndPlayerUserIdIn(eq(1L), any())).thenReturn(List.of(
                new WeekdayRule(1L, 1L, 5L, day.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(17, 0), false),
                new WeekdayRule(2L, 1L, 6L, day.getDayOfWeek(), LocalTime.of(12, 0), LocalTime.of(20, 0), false)));
        when(dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdIn(eq(1L), any())).thenReturn(List.of());

        @SuppressWarnings("unchecked")
        List<PossibleSessionWindowDTO> body =
                (List<PossibleSessionWindowDTO>) service().getPossibleDates(1L, 99L, List.of(5L, 6L)).getBody();

        PossibleSessionWindowDTO window = body.stream().filter(w -> w.getDate().equals(day)).findFirst().orElseThrow();
        assertThat(window.getStartTime()).isEqualTo(LocalTime.of(12, 0));
        assertThat(window.getEndTime()).isEqualTo(LocalTime.of(17, 0));
        assertThat(window.isAllDay()).isFalse();
    }
}

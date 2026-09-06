package org.wolvitor.Scheduling.services;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Scheduling.calculation.AvailabilityCalculator;
import org.wolvitor.Scheduling.calculation.DayWindow;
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
import org.wolvitor.common.utils.CampaignAuthUtils;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SchedulingService {

    // The horizon shown on the Player-View calendar (current + next month),
    // reused server-side for the DM's possible-dates search. Not
    // parameterized yet - flagged in the FE contract.
    private static final int CALENDAR_HORIZON_MONTHS = 2;

    private final CampaignRepository campaignRepository;
    private final DayAvailabilityRepository dayAvailabilityRepository;
    private final WeekdayRuleRepository weekdayRuleRepository;
    private final DayTimeOverrideRepository dayTimeOverrideRepository;
    private final DMStrikeoutRepository dmStrikeoutRepository;

    public ResponseEntity<?> getSheet(Long campaignId, Long playerUserId) {
        if (campaignRepository.findById(campaignId).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(buildSheet(campaignId, playerUserId));
    }

    // Deliberately NOT @Transactional, same reasoning as ConsentSheetService:
    // each save() below commits on its own, so a concurrent double-submit for
    // the same (campaign, player, date/weekday) surfaces as a clean 409
    // instead of an uncaught 500 or a rollback that undoes an earlier save
    // in this same request.
    public ResponseEntity<?> upsertSheet(Long campaignId, Long playerUserId, UpsertSchedulingSheetRequestDTO request) {
        if (campaignRepository.findById(campaignId).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<DayColorDTO> dayColors = request.getDayColors();
        if (dayColors != null) {
            ResponseEntity<?> validationError = validateDayColors(dayColors);
            if (validationError != null) return validationError;
        }
        List<WeekdayRuleDTO> weekdayRules = request.getWeekdayRules();
        if (weekdayRules != null) {
            ResponseEntity<?> validationError = validateWeekdayRules(weekdayRules);
            if (validationError != null) return validationError;
        }
        List<DayOverrideDTO> dayOverrides = request.getDayOverrides();
        if (dayOverrides != null) {
            ResponseEntity<?> validationError = validateDayOverrides(dayOverrides);
            if (validationError != null) return validationError;
        }

        if (dayColors != null) {
            for (DayColorDTO dto : dayColors) {
                DayAvailability entity = dayAvailabilityRepository
                        .findByCampaignIdAndPlayerUserIdAndDate(campaignId, playerUserId, dto.getDate())
                        .orElseGet(DayAvailability::new);
                entity.setCampaignId(campaignId);
                entity.setPlayerUserId(playerUserId);
                entity.setDate(dto.getDate());
                entity.setColor(dto.getColor());
                try {
                    dayAvailabilityRepository.save(entity);
                } catch (DataIntegrityViolationException e) {
                    return conflict();
                }
            }
        }
        if (weekdayRules != null) {
            for (WeekdayRuleDTO dto : weekdayRules) {
                WeekdayRule entity = weekdayRuleRepository
                        .findByCampaignIdAndPlayerUserIdAndDayOfWeek(campaignId, playerUserId, dto.getDayOfWeek())
                        .orElseGet(WeekdayRule::new);
                entity.setCampaignId(campaignId);
                entity.setPlayerUserId(playerUserId);
                entity.setDayOfWeek(dto.getDayOfWeek());
                entity.setAllDay(dto.isAllDay());
                // All-Day is non-restraining - don't keep stale times around
                // for a weekday the player has since marked all-day.
                entity.setStartTime(dto.isAllDay() ? null : dto.getStartTime());
                entity.setEndTime(dto.isAllDay() ? null : dto.getEndTime());
                try {
                    weekdayRuleRepository.save(entity);
                } catch (DataIntegrityViolationException e) {
                    return conflict();
                }
            }
        }
        if (dayOverrides != null) {
            for (DayOverrideDTO dto : dayOverrides) {
                if (dto.getStartTime() == null && dto.getEndTime() == null) {
                    // Both empty means "use the weekday rule" - clear any
                    // existing override rather than storing an empty row.
                    dayTimeOverrideRepository.deleteByCampaignIdAndPlayerUserIdAndDate(campaignId, playerUserId, dto.getDate());
                    continue;
                }
                DayTimeOverride entity = dayTimeOverrideRepository
                        .findByCampaignIdAndPlayerUserIdAndDate(campaignId, playerUserId, dto.getDate())
                        .orElseGet(DayTimeOverride::new);
                entity.setCampaignId(campaignId);
                entity.setPlayerUserId(playerUserId);
                entity.setDate(dto.getDate());
                entity.setStartTime(dto.getStartTime());
                entity.setEndTime(dto.getEndTime());
                try {
                    dayTimeOverrideRepository.save(entity);
                } catch (DataIntegrityViolationException e) {
                    return conflict();
                }
            }
        }

        return ResponseEntity.ok(buildSheet(campaignId, playerUserId));
    }

    public ResponseEntity<?> getStrikeouts(Long campaignId) {
        if (campaignRepository.findById(campaignId).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(sortedStrikeoutDates(campaignId));
    }

    public ResponseEntity<?> toggleStrikeout(Long campaignId, Long requesterUserId, StrikeoutToggleRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can strike out days"));
        }
        if (request == null || request.getDate() == null) {
            return badRequest("date is required");
        }

        Optional<DMStrikeout> existing = dmStrikeoutRepository.findByCampaignIdAndDate(campaignId, request.getDate());
        if (existing.isPresent()) {
            dmStrikeoutRepository.delete(existing.get());
        } else {
            try {
                dmStrikeoutRepository.save(new DMStrikeout(null, campaignId, request.getDate()));
            } catch (DataIntegrityViolationException e) {
                return conflict();
            }
        }
        return ResponseEntity.ok(sortedStrikeoutDates(campaignId));
    }

    public ResponseEntity<?> getPossibleDates(Long campaignId, Long requesterUserId, List<Long> requestedPlayerIds) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Campaign campaign = campaignOptional.get();
        if (!CampaignAuthUtils.isDungeonMaster(campaign, requesterUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can view possible dates"));
        }

        Set<Long> memberIds = campaignMemberIds(campaign);
        List<Long> playerIds;
        if (requestedPlayerIds == null || requestedPlayerIds.isEmpty()) {
            playerIds = new ArrayList<>(memberIds);
        } else {
            for (Long id : requestedPlayerIds) {
                if (!memberIds.contains(id)) {
                    return badRequest("playerIds must only contain members of this campaign");
                }
            }
            playerIds = requestedPlayerIds;
        }
        if (playerIds.isEmpty()) {
            return ResponseEntity.ok(List.of());
        }

        Map<Long, Map<LocalDate, AvailabilityColor>> colorsByPlayer = new HashMap<>();
        for (DayAvailability a : dayAvailabilityRepository.findByCampaignIdAndPlayerUserIdIn(campaignId, playerIds)) {
            colorsByPlayer.computeIfAbsent(a.getPlayerUserId(), id -> new HashMap<>()).put(a.getDate(), a.getColor());
        }
        Map<Long, Map<DayOfWeek, WeekdayRule>> rulesByPlayer = new HashMap<>();
        for (WeekdayRule r : weekdayRuleRepository.findByCampaignIdAndPlayerUserIdIn(campaignId, playerIds)) {
            rulesByPlayer.computeIfAbsent(r.getPlayerUserId(), id -> new HashMap<>()).put(r.getDayOfWeek(), r);
        }
        Map<Long, Map<LocalDate, DayTimeOverride>> overridesByPlayer = new HashMap<>();
        for (DayTimeOverride o : dayTimeOverrideRepository.findByCampaignIdAndPlayerUserIdIn(campaignId, playerIds)) {
            overridesByPlayer.computeIfAbsent(o.getPlayerUserId(), id -> new HashMap<>()).put(o.getDate(), o);
        }
        Set<LocalDate> strikeouts = dmStrikeoutRepository.findByCampaignId(campaignId).stream()
                .map(DMStrikeout::getDate)
                .collect(Collectors.toSet());

        LocalDate rangeStart = LocalDate.now().withDayOfMonth(1);
        LocalDate rangeEnd = rangeStart.plusMonths(CALENDAR_HORIZON_MONTHS).minusDays(1);

        List<PossibleSessionWindowDTO> results = new ArrayList<>();
        for (LocalDate date = rangeStart; !date.isAfter(rangeEnd); date = date.plusDays(1)) {
            boolean struckOut = strikeouts.contains(date);
            List<DayWindow> perPlayerWindows = new ArrayList<>();
            for (Long playerId : playerIds) {
                AvailabilityColor color = colorsByPlayer.getOrDefault(playerId, Map.of()).get(date);
                WeekdayRule rule = rulesByPlayer.getOrDefault(playerId, Map.of()).get(date.getDayOfWeek());
                DayTimeOverride override = overridesByPlayer.getOrDefault(playerId, Map.of()).get(date);
                perPlayerWindows.add(AvailabilityCalculator.computeWindow(struckOut, color, rule, override));
            }
            DayWindow combined = AvailabilityCalculator.combine(perPlayerWindows);
            if (combined.available()) {
                results.add(new PossibleSessionWindowDTO(date, combined.startTime(), combined.endTime(), combined.allDay()));
            }
        }
        return ResponseEntity.ok(results);
    }

    private Set<Long> campaignMemberIds(Campaign campaign) {
        Set<Long> memberIds = new HashSet<>();
        if (campaign.getUsers() != null) {
            for (User user : campaign.getUsers()) memberIds.add(user.getId());
        }
        if (campaign.getOwner() != null) {
            memberIds.add(campaign.getOwner().getId());
        }
        if (campaign.getCoOwners() != null) {
            for (User user : campaign.getCoOwners()) memberIds.add(user.getId());
        }
        return memberIds;
    }

    private List<LocalDate> sortedStrikeoutDates(Long campaignId) {
        return dmStrikeoutRepository.findByCampaignId(campaignId).stream()
                .map(DMStrikeout::getDate)
                .sorted()
                .toList();
    }

    private SchedulingSheetDTO buildSheet(Long campaignId, Long playerUserId) {
        List<DayColorDTO> dayColors = dayAvailabilityRepository.findByCampaignIdAndPlayerUserId(campaignId, playerUserId).stream()
                .map(a -> new DayColorDTO(a.getDate(), a.getColor()))
                .sorted(Comparator.comparing(DayColorDTO::getDate))
                .toList();
        List<WeekdayRuleDTO> weekdayRules = weekdayRuleRepository.findByCampaignIdAndPlayerUserId(campaignId, playerUserId).stream()
                .map(r -> new WeekdayRuleDTO(r.getDayOfWeek(), r.getStartTime(), r.getEndTime(), r.isAllDay()))
                .sorted(Comparator.comparing(WeekdayRuleDTO::getDayOfWeek))
                .toList();
        List<DayOverrideDTO> dayOverrides = dayTimeOverrideRepository.findByCampaignIdAndPlayerUserId(campaignId, playerUserId).stream()
                .map(o -> new DayOverrideDTO(o.getDate(), o.getStartTime(), o.getEndTime()))
                .sorted(Comparator.comparing(DayOverrideDTO::getDate))
                .toList();
        return new SchedulingSheetDTO(dayColors, weekdayRules, dayOverrides);
    }

    private ResponseEntity<?> validateDayColors(List<DayColorDTO> dayColors) {
        List<LocalDate> dates = new ArrayList<>();
        for (DayColorDTO dto : dayColors) {
            if (dto.getDate() == null) return badRequest("date is required for every dayColors entry");
            if (dto.getColor() == null) return badRequest("color is required for every dayColors entry");
            dates.add(dto.getDate());
        }
        if (new HashSet<>(dates).size() != dates.size()) return badRequest("duplicate date in dayColors");
        return null;
    }

    private ResponseEntity<?> validateWeekdayRules(List<WeekdayRuleDTO> weekdayRules) {
        List<DayOfWeek> days = new ArrayList<>();
        for (WeekdayRuleDTO dto : weekdayRules) {
            if (dto.getDayOfWeek() == null) return badRequest("dayOfWeek is required for every weekdayRules entry");
            days.add(dto.getDayOfWeek());
            if (!dto.isAllDay()) {
                if (dto.getStartTime() == null || dto.getEndTime() == null) {
                    return badRequest("startTime and endTime are required unless allDay is set");
                }
                if (!dto.getStartTime().isBefore(dto.getEndTime())) {
                    return badRequest("startTime must be before endTime");
                }
            }
        }
        if (new HashSet<>(days).size() != days.size()) return badRequest("duplicate dayOfWeek in weekdayRules");
        return null;
    }

    private ResponseEntity<?> validateDayOverrides(List<DayOverrideDTO> dayOverrides) {
        List<LocalDate> dates = new ArrayList<>();
        for (DayOverrideDTO dto : dayOverrides) {
            if (dto.getDate() == null) return badRequest("date is required for every dayOverrides entry");
            dates.add(dto.getDate());
            boolean startMissing = dto.getStartTime() == null;
            boolean endMissing = dto.getEndTime() == null;
            if (startMissing != endMissing) {
                return badRequest("startTime and endTime must both be set, or both left empty to clear the override");
            }
            if (!startMissing && !dto.getStartTime().isBefore(dto.getEndTime())) {
                return badRequest("startTime must be before endTime");
            }
        }
        if (new HashSet<>(dates).size() != dates.size()) return badRequest("duplicate date in dayOverrides");
        return null;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "concurrent save for the same entry, please retry"));
    }
}

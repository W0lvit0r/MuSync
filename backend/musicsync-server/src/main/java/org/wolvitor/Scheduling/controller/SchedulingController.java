package org.wolvitor.Scheduling.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.Scheduling.services.SchedulingService;
import org.wolvitor.dtos.Scheduling.StrikeoutToggleRequestDTO;
import org.wolvitor.dtos.Scheduling.UpsertSchedulingSheetRequestDTO;

import java.util.List;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SchedulingController {

    private final SchedulingService schedulingService;

    @GetMapping("/{campaignId}/scheduling-sheet")
    public ResponseEntity<?> getSheet(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long currentUserId,
            // Whose sheet to read. Every campaign member may read every other
            // member's sheet (the group availability view); the auth interceptor
            // has already checked membership of the caller.
            @RequestParam(value = "userId", required = false) Long playerId) {
        return schedulingService.getSheet(campaignId, playerId == null ? currentUserId : playerId);
    }

    @PostMapping("/{campaignId}/scheduling-sheet")
    public ResponseEntity<?> upsertSheet(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody UpsertSchedulingSheetRequestDTO request) {
        return schedulingService.upsertSheet(campaignId, userId, request);
    }

    // Open to any campaign member, not just the DM - the Player-View needs
    // this to grey out struck-out days too.
    @GetMapping("/{campaignId}/scheduling-strikeouts")
    public ResponseEntity<?> getStrikeouts(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return schedulingService.getStrikeouts(campaignId);
    }

    @PostMapping("/{campaignId}/scheduling-strikeouts")
    public ResponseEntity<?> toggleStrikeout(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody StrikeoutToggleRequestDTO request) {
        return schedulingService.toggleStrikeout(campaignId, userId, request);
    }

    @GetMapping("/{campaignId}/scheduling-possible-dates")
    public ResponseEntity<?> getPossibleDates(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestParam(value = "playerIds", required = false) List<Long> playerIds) {
        return schedulingService.getPossibleDates(campaignId, userId, playerIds);
    }
}

package org.wolvitor.PotionCraft.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.PotionCraft.services.TeamUpService;
import org.wolvitor.dtos.PotionCraft.InitiateTeamUpRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpRollRequestDTO;

@RestController
@RequestMapping("api/potioncraft")
@RequiredArgsConstructor
public class TeamUpController {

    private final TeamUpService teamUpService;

    @PostMapping("/{campaignId}/teamup")
    public ResponseEntity<?> initiate(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody InitiateTeamUpRequestDTO request) {
        return teamUpService.initiate(campaignId, userId, request);
    }

    @PostMapping("/{campaignId}/teamup/{sessionId}/roll")
    public ResponseEntity<?> roll(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("sessionId") Long sessionId,
            @CurrentUser Long userId,
            @RequestBody TeamUpRollRequestDTO request) {
        return teamUpService.roll(campaignId, sessionId, userId, request);
    }

    @PostMapping("/{campaignId}/teamup/{sessionId}/abort")
    public ResponseEntity<?> abort(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("sessionId") Long sessionId,
            @CurrentUser Long userId) {
        return teamUpService.abort(campaignId, sessionId, userId);
    }
}

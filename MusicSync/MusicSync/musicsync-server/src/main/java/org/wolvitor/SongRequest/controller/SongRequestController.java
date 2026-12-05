package org.wolvitor.SongRequest.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.SongRequest.services.SongRequestService;
import org.wolvitor.dtos.SongRequest.CreateSongRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SongRequestController {

    private final SongRequestService songRequestService;

    @PostMapping("/{campaignId}/song-requests")
    public ResponseEntity<?> create(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody CreateSongRequestDTO request) {
        return songRequestService.create(campaignId, userId, request);
    }

    @GetMapping("/{campaignId}/song-requests")
    public ResponseEntity<?> listPending(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return songRequestService.listPending(campaignId, userId);
    }

    @DeleteMapping("/{campaignId}/song-requests/{requestId}")
    public ResponseEntity<?> decline(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("requestId") Long requestId,
            @CurrentUser Long userId) {
        return songRequestService.decline(campaignId, requestId, userId);
    }

    @PostMapping("/{campaignId}/song-requests/{requestId}/play")
    public ResponseEntity<?> play(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("requestId") Long requestId,
            @CurrentUser Long userId) {
        return songRequestService.play(campaignId, requestId, userId);
    }
}

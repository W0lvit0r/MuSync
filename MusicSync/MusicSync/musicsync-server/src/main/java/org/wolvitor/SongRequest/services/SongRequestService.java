package org.wolvitor.SongRequest.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicTrack;
import org.wolvitor.MuSync.repos.MusicTrackRepository;
import org.wolvitor.SongRequest.entities.SongRequest;
import org.wolvitor.SongRequest.repos.SongRequestRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.SongRequest.CreateSongRequestDTO;
import org.wolvitor.dtos.SongRequest.SongRequestDTO;
import org.wolvitor.events.MusicEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SongRequestService {

    private final SongRequestRepository songRequestRepository;
    private final MusicTrackRepository musicTrackRepository;
    private final CampaignRepository campaignRepository;
    private final SongRequestDtoAssembler songRequestDtoAssembler;
    private final SongRequestBroadcaster songRequestBroadcaster;
    private final SimpMessagingTemplate messagingTemplate;

    public ResponseEntity<?> create(Long campaignId, Long requesterUserId, CreateSongRequestDTO request) {
        if (request.getMusicTrackId() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "musicTrackId is required"));
        }

        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Optional<MusicTrack> trackOptional = musicTrackRepository.findById(request.getMusicTrackId());
        if (trackOptional.isEmpty() || !belongsToCampaign(trackOptional.get(), campaignId)) {
            return ResponseEntity.notFound().build();
        }

        SongRequest songRequest = new SongRequest(null, campaignId, requesterUserId, trackOptional.get(), Instant.now());
        SongRequest saved = songRequestRepository.save(songRequest);
        songRequestBroadcaster.broadcast(campaignId);

        return ResponseEntity.status(HttpStatus.CREATED).body(songRequestDtoAssembler.toDto(saved));
    }

    public ResponseEntity<?> listPending(Long campaignId, Long requesterUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can view pending song requests"));
        }

        var requests = songRequestRepository.findByCampaignIdOrderByRequestedAtAsc(campaignId)
                .stream()
                .map(songRequestDtoAssembler::toDto)
                .toList();
        return ResponseEntity.ok(requests);
    }

    public ResponseEntity<?> decline(Long campaignId, Long requestId, Long requesterUserId) {
        Optional<SongRequest> songRequestOptional = requireDmAndRequest(campaignId, requestId, requesterUserId);
        if (songRequestOptional == null) {
            return dmOrCampaignErrorResponse(campaignId, requesterUserId, requestId);
        }
        if (songRequestOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        songRequestRepository.delete(songRequestOptional.get());
        songRequestBroadcaster.broadcast(campaignId);
        return ResponseEntity.ok().build();
    }

    public ResponseEntity<?> play(Long campaignId, Long requestId, Long requesterUserId) {
        Optional<SongRequest> songRequestOptional = requireDmAndRequest(campaignId, requestId, requesterUserId);
        if (songRequestOptional == null) {
            return dmOrCampaignErrorResponse(campaignId, requesterUserId, requestId);
        }
        if (songRequestOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        SongRequest songRequest = songRequestOptional.get();
        MusicTrack track = songRequest.getMusicTrack();
        MusicEvent event = new MusicEvent("PLAY", track.getTitle(), track.getArtist(), false);
        messagingTemplate.convertAndSend("/topic/campaign/" + campaignId + "/music", event);

        songRequestRepository.delete(songRequest);
        songRequestBroadcaster.broadcast(campaignId);
        return ResponseEntity.ok().build();
    }

    // Returns null if the campaign/DM check itself failed (caller re-derives the
    // right error response), Optional.empty() if the DM check passed but the
    // request wasn't found, or the found request otherwise.
    private Optional<SongRequest> requireDmAndRequest(Long campaignId, Long requestId, Long requesterUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty() || !CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return null;
        }
        return songRequestRepository.findByIdAndCampaignId(requestId, campaignId);
    }

    private ResponseEntity<?> dmOrCampaignErrorResponse(Long campaignId, Long requesterUserId, Long requestId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "only the campaign's DM can manage song requests"));
    }

    private boolean belongsToCampaign(MusicTrack track, Long campaignId) {
        if (track instanceof LocalMusicFile local) {
            return local.getCampaign() != null && local.getCampaign().getId().equals(campaignId);
        }
        return true;
    }
}

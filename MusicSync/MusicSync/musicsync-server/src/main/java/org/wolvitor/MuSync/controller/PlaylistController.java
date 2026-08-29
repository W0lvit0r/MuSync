package org.wolvitor.MuSync.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.MuSync.Playlists.PlaylistSendDTO;
import org.wolvitor.dtos.MuSync.Playlists.PlaylistWriteDTO;
import org.wolvitor.MuSync.repos.MusicFileRepository;
import org.wolvitor.MuSync.services.PlaylistService;

import java.util.List;

@RestController
@RequestMapping("/api/playlist")
@RequiredArgsConstructor
public class PlaylistController {

    private final MusicFileRepository musicRepo;

    private final PlaylistService service;

    @GetMapping("/{id}")
    public ResponseEntity<PlaylistSendDTO> getPlaylist(@PathVariable("id") Long playlistId) {
        return ResponseEntity.ok().body(service.getPlaylistById(playlistId));
    }

    @GetMapping("/{campaignId}/all")
    public ResponseEntity<List<PlaylistSendDTO>> getAllPlaylistsOfCampaign(@PathVariable("campaignId") Long campaignId) {
        return ResponseEntity.ok().body(service.getAllPlaylistOfCampaign(campaignId));
    }

    @PostMapping("/{campaignId}")
    public ResponseEntity<PlaylistSendDTO> savePlaylist(@PathVariable("campaignId") Long campaignId, @RequestBody PlaylistWriteDTO dto) {
        return ResponseEntity.ok().body(service.savePlaylist(dto, campaignId));
    }

    @PutMapping("/{playlistId}")
    public ResponseEntity<PlaylistSendDTO> updatePlaylist(@PathVariable("playlistId") Long playlistId, @RequestBody PlaylistWriteDTO dto) {
        return ResponseEntity.ok().body(service.updatePlaylist(dto, playlistId));
    }

    @DeleteMapping("/{playlistId}")
    public ResponseEntity<String> deletePlaylist(@PathVariable("playlistId") Long playlistId) {
        service.deletePlaylistById(playlistId);
        return ResponseEntity.ok().build();
    }
}
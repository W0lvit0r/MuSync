package org.wolvitor.MuSync.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.MuSync.Playlists.MusicTrackDTO;
import org.wolvitor.MuSync.entities.MusicTrack;
import org.wolvitor.enums.SourceType;
import org.wolvitor.MuSync.repos.LocalMusicFileRepository;
import org.wolvitor.MuSync.repos.MusicFileRepository;
import org.wolvitor.MuSync.repos.MusicTrackRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/music")
@RequiredArgsConstructor
public class MusicController {

    @Value("${musicsync.music-dir}")
    private String musicDir;

    private final MusicFileRepository musicRepo;

    private final LocalMusicFileRepository localMusicRepo;

    private final MusicTrackRepository musicTrackRepository;

    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> downloadMusicFile(@PathVariable("id") Long id) throws IOException {
        MusicTrack file = musicTrackRepository.findById(id).orElseThrow();
        Path path = Paths.get(musicDir, file.getFileName());

        UrlResource resource = new UrlResource(path.toUri());

        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(resource)
                        .orElse(MediaType.APPLICATION_OCTET_STREAM))
                .contentLength(resource.contentLength())
                .body(resource);
    }

    @GetMapping("/all")
    public List<MusicTrackDTO> getAllMusicFiles(@RequestParam("campaignId") Long campaignId, @RequestParam("localMode") boolean localMode) {
        //TODO: In Service auslagern

        List<MusicTrackDTO> remoteFiles = new java.util.ArrayList<>(musicTrackRepository.findRemoteTracks().stream()
                .map(file -> new MusicTrackDTO(file.getId(), file.getTitle(), file.getFileName(), file.getArtist(), SourceType.REMOTE))
                .toList());

        List<MusicTrackDTO> dtos = new ArrayList<>(remoteFiles);

        if(localMode) {
            List<MusicTrackDTO> localFiles = new java.util.ArrayList<>(musicTrackRepository.findLocalTracks(campaignId).stream()
                    .map(file -> new MusicTrackDTO(file.getId(), file.getTitle(), file.getFileName(), file.getArtist(), SourceType.LOCAL))
                    .toList());
            dtos.addAll(localFiles);
        }

        return dtos;
    }



}
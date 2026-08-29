package org.wolvitor.MuSync.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardTrackDTO;
import org.wolvitor.MuSync.entities.SoundboardTrack;
import org.wolvitor.enums.SourceType;
import org.wolvitor.MuSync.repos.LocalSoundboardFileRepository;
import org.wolvitor.MuSync.repos.SoundboardTrackRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/soundboard")
@RequiredArgsConstructor
public class SoundboardController {

    @Value("${musicsync.soundboard-dir}")
    private String musicDir;

    private final SoundboardTrackRepository soundboardTrackRepository;

    private final LocalSoundboardFileRepository localMusicRepo;

    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> getSoundboardFile(@PathVariable("id") Long fileId) throws IOException {
        SoundboardTrack file = soundboardTrackRepository.findById(fileId).orElseThrow();
        Path path = Paths.get(musicDir + file.getFileName());
        UrlResource resource = new UrlResource(path.toUri());

        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(resource)
                        .orElse(MediaType.APPLICATION_OCTET_STREAM))
                .contentLength(resource.contentLength())
                .body(resource);
    }

    @GetMapping("/all")
    public List<SoundboardTrackDTO> getAllSoundboardFiles(@RequestParam("campaignId") Long campaignId, @RequestParam("localMode") boolean localMode) {
        //TODO: In Service auslagern

        List<SoundboardTrackDTO> remoteFiles = new java.util.ArrayList<>(soundboardTrackRepository.findRemoteTracks().stream()
                .map(file -> new SoundboardTrackDTO(file.getId(), file.getTitle(), file.getFileName(), file.getArtist(), SourceType.REMOTE))
                .toList());

        List<SoundboardTrackDTO> dtos = new ArrayList<>(remoteFiles);

        if(localMode) {
            List<SoundboardTrackDTO> localFiles = new java.util.ArrayList<>(soundboardTrackRepository.findLocalTracks(campaignId).stream()
                    .map(file -> new SoundboardTrackDTO(file.getId(), file.getTitle(), file.getFileName(), null, SourceType.LOCAL))
                    .toList());
            dtos.addAll(localFiles);
        }

        return dtos;
    }
}
package org.wolvitor.MuSync.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceTrackDTO;
import org.wolvitor.MuSync.entities.AmbienceTrack;
import org.wolvitor.enums.SourceType;
import org.wolvitor.MuSync.repos.AmbienceTrackRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/ambience")
@RequiredArgsConstructor
public class AmbienceController {

    @Value("${musicsync.ambience-dir}")
    private String ambienceDir;

    private final AmbienceTrackRepository ambienceTrackRepository;

    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> getAmbienceFile(@PathVariable("id") Long fileId) throws IOException {
        AmbienceTrack file = ambienceTrackRepository.findById(fileId).orElseThrow();
        Path path = Paths.get(ambienceDir + file.getFileName());
        UrlResource resource = new UrlResource(path.toUri());

        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(resource)
                        .orElse(MediaType.APPLICATION_OCTET_STREAM))
                .contentLength(resource.contentLength())
                .body(resource);
    }

    @GetMapping("/all")
    public List<AmbienceTrackDTO> getAllAmbienceFiles(@RequestParam("campaignId") Long campaignId, @RequestParam("localMode") boolean localMode) {
        //TODO: In Service auslagern

        List<AmbienceTrackDTO> remoteFiles = new java.util.ArrayList<>(ambienceTrackRepository.findRemoteTracks().stream()
                .map(file -> new AmbienceTrackDTO(file.getId(), file.getTitle(), file.getFileName(), file.getArtist(), SourceType.REMOTE))
                .toList());

        List<AmbienceTrackDTO> dtos = new ArrayList<>(remoteFiles);

        if(localMode) {
            List<AmbienceTrackDTO> localFiles = new java.util.ArrayList<>(ambienceTrackRepository.findLocalTracks(campaignId).stream()
                    .map(file -> new AmbienceTrackDTO(file.getId(), file.getTitle(), file.getFileName(), null, SourceType.LOCAL))
                    .toList());
            dtos.addAll(localFiles);
        }

        return dtos;
    }
}
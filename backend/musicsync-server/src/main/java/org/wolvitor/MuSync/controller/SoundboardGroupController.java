package org.wolvitor.MuSync.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardGroupSendDTO;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardGroupWriteDTO;
import org.wolvitor.MuSync.services.SoundboardGroupService;

import java.util.List;

@RestController
@RequestMapping("/api/soundboardgroup")
@RequiredArgsConstructor
public class SoundboardGroupController {

    private final SoundboardGroupService service;

    @GetMapping("/{id}")
    public ResponseEntity<SoundboardGroupSendDTO> getSoundboardGroup(@PathVariable("id") Long groupId) {
        return ResponseEntity.ok().body(service.getSoundboardGroupById(groupId));
    }

    @GetMapping("/{campaignId}/all")
    public ResponseEntity<List<SoundboardGroupSendDTO>> getAllSoundboardGroupsOfCampaign(@PathVariable("campaignId") Long campaignId) {
        return ResponseEntity.ok().body(service.getAllSoundboardGroupOfCampaign(campaignId));
    }

    @PostMapping("/{campaignId}")
    public ResponseEntity<SoundboardGroupSendDTO> saveSoundboardGroup(@PathVariable("campaignId") Long campaignId, @RequestBody SoundboardGroupWriteDTO dto) {
        return ResponseEntity.ok().body(service.saveSoundboardGroup(dto, campaignId));
    }

    @PutMapping("/{groupId}")
    public ResponseEntity<SoundboardGroupSendDTO> updateSoundboardGroup(@PathVariable("groupId") Long groupId, @RequestBody SoundboardGroupWriteDTO dto) {
        return ResponseEntity.ok().body(service.updateSoundboardGroup(dto, groupId));
    }

    @DeleteMapping("/{groupId}")
    public ResponseEntity<String> deleteSoundboardGroup(@PathVariable("groupId") Long groupId) {
        service.deleteSoundboardGroupById(groupId);
        return ResponseEntity.ok().build();
    }
}
package org.wolvitor.MuSync.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceGroupSendDTO;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceGroupWriteDTO;
import org.wolvitor.MuSync.services.AmbienceGroupService;

import java.util.List;

@RestController
@RequestMapping("/api/ambiencegroup")
@RequiredArgsConstructor
public class AmbienceGroupController {

    private final AmbienceGroupService service;

    @GetMapping("/{id}")
    public ResponseEntity<AmbienceGroupSendDTO> getAmbienceGroup(@PathVariable("id") Long groupId) {
        return ResponseEntity.ok().body(service.getAmbienceGroupById(groupId));
    }

    @GetMapping("/{campaignId}/all")
    public ResponseEntity<List<AmbienceGroupSendDTO>> getAllAmbienceGroupsOfCampaign(@PathVariable("campaignId") Long campaignId) {
        return ResponseEntity.ok().body(service.getAllAmbienceGroupOfCampaign(campaignId));
    }

    @PostMapping("/{campaignId}")
    public ResponseEntity<AmbienceGroupSendDTO> saveAmbienceGroup(@PathVariable("campaignId") Long campaignId, @RequestBody AmbienceGroupWriteDTO dto) {
        return ResponseEntity.ok().body(service.saveAmbienceGroup(dto, campaignId));
    }

    @PutMapping("/{groupId}")
    public ResponseEntity<AmbienceGroupSendDTO> updateAmbienceGroup(@PathVariable("groupId") Long groupId, @RequestBody AmbienceGroupWriteDTO dto) {
        return ResponseEntity.ok().body(service.updateAmbienceGroup(dto, groupId));
    }

    @DeleteMapping("/{groupId}")
    public ResponseEntity<String> deleteAmbienceGroup(@PathVariable("groupId") Long groupId) {
        service.deleteAmbienceGroupById(groupId);
        return ResponseEntity.ok().build();
    }
}
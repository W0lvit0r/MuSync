package org.wolvitor.common.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.dtos.Campaign.CampaignDTO;
import org.wolvitor.dtos.Campaign.JoinCampaignDTO;
import org.wolvitor.dtos.Campaign.SettingsDTO;
import org.wolvitor.dtos.Campaign.SyncDTO;
import org.wolvitor.common.services.CampaignService;

import java.util.List;

@RestController
@RequestMapping("api/campaigns/")
@RequiredArgsConstructor
public class CampaignController {

    private final CampaignService campaignService;

    @GetMapping("/")
    public ResponseEntity<List<CampaignDTO>> getAllCampaigns(){
        return ResponseEntity.ok().body(campaignService.getAllCampaigns());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CampaignDTO> getCampaignById(@PathVariable("id") long campaignId)
    {
        return ResponseEntity.ok().body(campaignService.getCampaign(campaignId));
    }

    @GetMapping("/byUser/{userId}")
    public ResponseEntity<List<CampaignDTO>> getAllCampaignsOfUser(@PathVariable("userId") long userId) {
        return ResponseEntity.ok().body(campaignService.getAllCampaignsOfUser(userId));
    }

    @PostMapping("/create")
    public ResponseEntity<?> saveCampaign(@RequestBody CampaignDTO dto)
    {
        return campaignService.createCampaign(dto);
    }

    @PutMapping("/join")
    public ResponseEntity<?> addUserToCampaign(@RequestBody JoinCampaignDTO dto) {
        return campaignService.joinCampaign(dto);
    }

    @PutMapping("/leave")
    public ResponseEntity<CampaignDTO> deleteUserFromCampaign(@PathVariable("id") long campaignId, @PathVariable("userId") long userId) {
        return ResponseEntity.ok().body(campaignService.deleteUser(campaignId, userId));
    }

    //SETTINGS
    @GetMapping("/{id}/settings")
    public ResponseEntity<SettingsDTO> getSettingsById(@PathVariable(name = "id") Integer id)
    {
        return ResponseEntity.ok().body(campaignService.getSettingsByCampaignId(id));
    }

    @PutMapping("/{id}/settings")
    public ResponseEntity<SettingsDTO> saveUser(@PathVariable(name = "id") Integer id, @RequestBody SettingsDTO dto)
    {
        return campaignService.editSettings(id, dto);
    }

    @GetMapping("/{id}/sync")
    public ResponseEntity<?> syncServer(@PathVariable(name = "id") Integer id)
    {
        return ResponseEntity.ok().body(campaignService.sync());
    }

    @PostMapping("/{id}/sync")
    public ResponseEntity<?> syncEverything(@PathVariable(name = "id") Long id, @RequestBody SyncDTO dto)
    {
        return ResponseEntity.ok().body(campaignService.syncWithLocal(id, dto));
    }
}
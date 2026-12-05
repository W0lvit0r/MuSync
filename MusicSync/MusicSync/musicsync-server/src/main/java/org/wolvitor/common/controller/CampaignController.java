package org.wolvitor.common.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.common.auth.CurrentUser;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Campaign.CampaignDTO;
import org.wolvitor.dtos.Campaign.JoinCampaignDTO;
import org.wolvitor.dtos.Campaign.SettingsDTO;
import org.wolvitor.dtos.Campaign.SyncDTO;
import org.wolvitor.common.services.CampaignService;

import java.util.List;
import java.util.Map;

/**
 * Campaign membership is enforced by the auth interceptor for every route with
 * an {id}; the DM-only routes below additionally check ownership.
 */
@RestController
@RequestMapping("api/campaigns/")
@RequiredArgsConstructor
public class CampaignController {

    private final CampaignService campaignService;
    private final CampaignRepository campaignRepository;

    @GetMapping("/{id}")
    public ResponseEntity<CampaignDTO> getCampaignById(@PathVariable("id") long campaignId)
    {
        return ResponseEntity.ok().body(campaignService.getCampaign(campaignId));
    }

    // The path keeps {userId} for client compatibility, but a user may only
    // list their own campaigns.
    @GetMapping("/byUser/{userId}")
    public ResponseEntity<List<CampaignDTO>> getAllCampaignsOfUser(@PathVariable("userId") long userId,
                                                                   @CurrentUser Long currentUserId) {
        if (userId != currentUserId) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok().body(campaignService.getAllCampaignsOfUser(currentUserId));
    }

    @PostMapping("/create")
    public ResponseEntity<?> saveCampaign(@RequestBody CampaignDTO dto, @CurrentUser Long currentUserId)
    {
        // The creator is always the owner, whatever the body says.
        dto.setOwnerId(currentUserId);
        return campaignService.createCampaign(dto);
    }

    @PutMapping("/join")
    public ResponseEntity<?> addUserToCampaign(@RequestBody JoinCampaignDTO dto, @CurrentUser Long currentUserId) {
        dto.setUserId(currentUserId);
        return campaignService.joinCampaign(dto);
    }

    @PutMapping("/{id}/leave")
    public ResponseEntity<?> deleteUserFromCampaign(@PathVariable("id") long campaignId, @CurrentUser Long currentUserId) {
        if (campaignRepository.isOwner(campaignId, currentUserId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "The DM can't leave their own campaign."));
        }
        return ResponseEntity.ok().body(campaignService.deleteUser(campaignId, currentUserId));
    }

    //SETTINGS
    @GetMapping("/{id}/settings")
    public ResponseEntity<SettingsDTO> getSettingsById(@PathVariable(name = "id") Integer id)
    {
        return ResponseEntity.ok().body(campaignService.getSettingsByCampaignId(id));
    }

    @PutMapping("/{id}/settings")
    public ResponseEntity<SettingsDTO> saveUser(@PathVariable(name = "id") Integer id,
                                                @RequestBody SettingsDTO dto,
                                                @CurrentUser Long currentUserId)
    {
        if (!campaignRepository.isOwner(id.longValue(), currentUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return campaignService.editSettings(id, dto);
    }

    @GetMapping("/{id}/sync")
    public ResponseEntity<?> syncServer(@PathVariable(name = "id") Integer id, @CurrentUser Long currentUserId)
    {
        if (!campaignRepository.isOwner(id.longValue(), currentUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok().body(campaignService.sync());
    }

    @PostMapping("/{id}/sync")
    public ResponseEntity<?> syncEverything(@PathVariable(name = "id") Long id,
                                            @RequestBody SyncDTO dto,
                                            @CurrentUser Long currentUserId)
    {
        if (!campaignRepository.isOwner(id, currentUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok().body(campaignService.syncWithLocal(id, dto));
    }
}

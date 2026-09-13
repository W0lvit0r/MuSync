package org.wolvitor.common.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.startup.BarbarianClassSeeder;
import org.wolvitor.MuSync.services.MusicSyncService;
import org.wolvitor.dtos.Campaign.CampaignDTO;
import org.wolvitor.dtos.Campaign.JoinCampaignDTO;
import org.wolvitor.dtos.Campaign.SettingsDTO;
import org.wolvitor.dtos.Campaign.SyncDTO;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CampaignService {

    @Autowired
    private final CampaignRepository campaignRepository;

    @Autowired
    private final SettingsService settingsService;

    @Autowired
    private final UserService userService;

    @Autowired
    private final MusicSyncService musicSyncService;

    @Autowired
    private final BarbarianClassSeeder barbarianClassSeeder;

    public List<CampaignDTO> getAllCampaigns() {
        List<Campaign> campaigns = campaignRepository.findAll();
        List<CampaignDTO> dtos = new ArrayList<>();

        campaigns.forEach(campaign -> {
            dtos.add(toDto(campaign));
        });

        return dtos;
    }

    public List<CampaignDTO> getAllCampaignsOfUser(long userId) {
        List<Campaign> campaigns = campaignRepository.findAllByUserId(userId);
        List<CampaignDTO> dtos = new ArrayList<>();

        campaigns.forEach(campaign -> {
            dtos.add(toDto(campaign));
        });

        return dtos;
    }

    public CampaignDTO getCampaign(Long id) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(id);
        return campaignOptional.map(this::toDto).orElse(null);
    }

    public Campaign getCampaignEntityById(Long id) {
        return campaignRepository.findById(id).orElse(null);
    }

    public ResponseEntity<?> createCampaign(CampaignDTO dto) {
        //Check if Join Code is unique
        if(!isCodeUnique(dto.getPasscode())) {
            if (!isCodeUnique(dto.getPasscode())) {
                return ResponseEntity
                        .status(HttpStatus.CONFLICT)
                        .body(Map.of("message", "Code " + dto.getPasscode() + " is already in use."));
            }
        }

        User owner = userService.getUserById(dto.getOwnerId());

        SettingsEntity settingsEntity = settingsService.createDefaultSettings(dto.getName());

        Campaign saved = campaignRepository.save(new Campaign(
                dto.getName(),
                dto.getPasscode(),
                Collections.singletonList(owner),
                owner,
                Collections.emptyList(),
                settingsEntity));
        barbarianClassSeeder.seedForCampaign(saved.getId());

        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> joinCampaign (JoinCampaignDTO dto) {
        Optional<Campaign> optional = campaignRepository.findByPasscode(dto.getPasscode());

        //Check if Campaign with this passcode exists
        if(optional.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Campaign doesn't exist."));
        }

        //Check if Campaign already has the user as member
        if(isUserInCampaign(dto.getUserId(), optional.get())) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "You are already part of this campaign."));
        }

        Campaign entity = optional.get();
        entity.getUsers().add(userService.getUserById(dto.getUserId()));
        campaignRepository.save(entity);

        return ResponseEntity.ok().build();
    }

    public CampaignDTO addUser(long campaignId, long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if(campaignOptional.isEmpty()) {
            return null;
        }
        Campaign entity = campaignOptional.get();
        entity.getUsers().add(userService.getUserById(userId));

        return toDto(campaignRepository.save(entity));
    }

    public CampaignDTO deleteUser(long campaignId, long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if(campaignOptional.isEmpty()) {
            return null;
        }
        Campaign entity = campaignOptional.get();
        Optional<User> user = entity.getUsers().stream().filter(userInEntity -> userInEntity.getId() == userId).findAny();

        if(user.isEmpty()){
            return null;
        }

        entity.getUsers().remove(user.get());

        return toDto(campaignRepository.save(entity));
    }

    public SettingsDTO getSettingsByCampaignId(long campaignid){
        Optional<Campaign> optional = campaignRepository.findById(campaignid);
        if(optional.isPresent()) {
            return settingsService.getSettingsById(optional.get().getSettings().getId());
        }
        return null;
    }

    public ResponseEntity<SettingsDTO> editSettings (long campaignId, SettingsDTO dto){
        Optional<Campaign> optional = campaignRepository.findById(campaignId);
        if(optional.isPresent()) {
            return settingsService.editSettings(optional.get().getSettings().getId(), dto);
        }
        return null;
    }

    public ResponseEntity<?> sync() {
        //Server-Side
        musicSyncService.syncMusicDirectory();
        musicSyncService.syncAmbienceDirectory();
        musicSyncService.syncSoundboardDirectory();

        return ResponseEntity.ok().build();
    }

    public ResponseEntity<?> syncWithLocal(Long campaignId, SyncDTO dto) {
        //Server-Side
        musicSyncService.syncMusicDirectory();
        musicSyncService.syncAmbienceDirectory();
        musicSyncService.syncSoundboardDirectory();

        //Client-Side
        musicSyncService.syncLocalMusicDirectory(campaignId, dto.getMusicTitles());
        musicSyncService.syncLocalAmbienceDirectory(campaignId, dto.getAmbienceTitles());
        musicSyncService.syncLocalSoundboardDirectory(campaignId, dto.getSoundboardTitles());

        return ResponseEntity.ok().build();
    }

    private CampaignDTO toDto(Campaign entity) {
        CampaignDTO result = new CampaignDTO();
        result.setId(entity.getId());
        result.setName(entity.getName());
        result.setPasscode(entity.getPasscode());
        result.setUserIds(entity.getUsers().stream().map(User::getId).toList());
        result.setOwnerId(entity.getOwner().getId());
        result.setCoOwnerIds(entity.getCoOwners().stream().map(User::getId).toList());
        return result;
    }

    private Campaign toEntity(CampaignDTO dto) {
        Campaign result = new Campaign();
        result.setName(dto.getName());
        result.setPasscode(dto.getPasscode());
        result.setUsers(dto.getUserIds().stream().map(userService::getUserById).toList());
        result.setOwner(userService.getUserById(dto.getOwnerId()));
        result.setCoOwners(dto.getCoOwnerIds().stream().map(userService::getUserById).toList());
        return result;
    }

    private boolean isCodeUnique(String code) {
        return campaignRepository.findAll().stream().noneMatch((campaign -> campaign.getPasscode().equals(code)));
    }

    private boolean isUserInCampaign(Long id, Campaign campaign) {
        return campaign.getUsers().stream().anyMatch(user -> Objects.equals(user.getId(), id));
    }

}

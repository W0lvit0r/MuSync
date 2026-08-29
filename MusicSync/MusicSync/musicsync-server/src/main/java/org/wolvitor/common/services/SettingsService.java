package org.wolvitor.common.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.dtos.Campaign.SettingsDTO;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.repos.SettingsRepository;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SettingsService {

    @Autowired
    private final SettingsRepository settingsRepository;

    public SettingsDTO getSettingsById(long settingsId){
        Optional<SettingsEntity> optionalSettings = this.settingsRepository.findById(settingsId);
        if(optionalSettings.isPresent()) {
            return entityToDTO(optionalSettings.get());
        }
        return null;
    }

    public ResponseEntity<SettingsDTO> editSettings (long settingsId, SettingsDTO dto){
        Optional<SettingsEntity> optionalSettings = this.settingsRepository.findById(settingsId);

        if(optionalSettings.isPresent()) {
            SettingsEntity entity = optionalSettings.get();
            entity.setCampaignName(dto.getCampaignName());
            entity.setLocalMode(dto.getLocalMode());

            SettingsEntity savedEntity = settingsRepository.save(entity);
            return ResponseEntity.ok().body(entityToDTO(savedEntity));
        }
        return null;
    }

    public SettingsEntity createDefaultSettings(String name) {
        SettingsEntity settingsEntity = new SettingsEntity();
        settingsEntity.setLocalMode(false);
        settingsEntity.setCampaignName(name);
        return settingsRepository.save(settingsEntity);
    }

    private SettingsDTO entityToDTO(SettingsEntity entity) {
        SettingsDTO dto = new SettingsDTO();
        dto.setCampaignName(entity.getCampaignName());
        dto.setLocalMode(entity.getLocalMode());
        return dto;
    }

}

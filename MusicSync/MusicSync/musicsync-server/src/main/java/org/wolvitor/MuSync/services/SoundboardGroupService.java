package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardGroupSendDTO;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardGroupWriteDTO;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardSlotSendDTO;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardSlotWriteDTO;
import org.wolvitor.dtos.MuSync.Soundboard.SoundboardTrackDTO;
import org.wolvitor.MuSync.entities.SoundboardGroup;
import org.wolvitor.MuSync.entities.SoundboardSlot;
import org.wolvitor.MuSync.entities.SoundboardTrack;
import org.wolvitor.MuSync.repos.SoundboardGroupRepository;
import org.wolvitor.common.services.CampaignService;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SoundboardGroupService {

    @Autowired
    private final SoundboardGroupRepository soundboardGroupRepository;

    @Autowired
    private final SoundboardService soundboardService;

    @Autowired
    private final CampaignService campaignService;

    public List<SoundboardGroupSendDTO> getAllSoundboardGroupOfCampaign(Long campaignid) {
        List<SoundboardGroup> entities = soundboardGroupRepository.findByCampaignId(campaignid);
        List<SoundboardGroupSendDTO> dtos = new ArrayList<>();

        for(SoundboardGroup soundboardGroup : entities) {
            dtos.add(entityToSendDTO(soundboardGroup));
        }

        return dtos;
    }

    public SoundboardGroupSendDTO getSoundboardGroupById(Long id) {
        return entityToSendDTO(soundboardGroupRepository.findById(id).orElse(null));
    }

    public SoundboardGroupSendDTO saveSoundboardGroup(SoundboardGroupWriteDTO dto, Long campaignId) {
        return entityToSendDTO(soundboardGroupRepository.save(writeDTOToEntity(dto, campaignId)));
    }

    public SoundboardGroupSendDTO updateSoundboardGroup(SoundboardGroupWriteDTO dto, Long soundboardGroupId) {
        SoundboardGroup original = soundboardGroupRepository.findById(soundboardGroupId).orElseThrow();

        //update Name
        original.setName(dto.getName());

        //Update Slots
        List<SoundboardSlot> existing = original.getSlots();
        existing.clear();  // Hibernate tracks deletions

        for(SoundboardSlotWriteDTO slotDTO : dto.getSlots()) {
            if(slotDTO.getSoundId() != null) {
                SoundboardSlot slot = new SoundboardSlot(
                        slotDTO.getRelativeId(),
                        slotDTO.getLabel(),
                        soundboardService.findById(slotDTO.getSoundId()),
                        slotDTO.getColor()
                );
                slot.setGroup(original); // important!
                existing.add(slot);      // Hibernate tracks additions
            }
        }

        return entityToSendDTO(soundboardGroupRepository.save(original));
    }

    public void deleteSoundboardGroupById(Long soundboardGroupId) {
        soundboardGroupRepository.deleteById(soundboardGroupId);
    }

    private SoundboardGroupSendDTO entityToSendDTO (SoundboardGroup entity) {
        SoundboardGroupSendDTO dto = new SoundboardGroupSendDTO();
        dto.setName(entity.getName());
        dto.setId(entity.getId());
        List<SoundboardSlotSendDTO> slotDTOs = new ArrayList<>();

        if (entity.getSlots() != null) {
            for (SoundboardSlot slot : entity.getSlots()) {
                SoundboardTrackDTO fileDTO = slot.getSound() != null ? soundboardFileEntityToDTO(slot.getSound()) : null;
                slotDTOs.add(new SoundboardSlotSendDTO(slot.getRelativeId(), slot.getLabel(), fileDTO, slot.getColor()));
            }
        }
        dto.setSlots(slotDTOs);
        return dto;
    }

    private SoundboardGroup writeDTOToEntity (SoundboardGroupWriteDTO dto, Long campaignId) {
        SoundboardGroup entity = new SoundboardGroup();
        entity.setName(dto.getName());
        entity.setCampaign(campaignService.getCampaignEntityById(campaignId));
        List<SoundboardSlot> slots = new ArrayList<>();

        for (SoundboardSlotWriteDTO slot : dto.getSlots()) {
            if (slot.getSoundId() == null) {
                continue;
            }
            slots.add(new SoundboardSlot(slot.getRelativeId(), entity, slot.getLabel(), soundboardService.findById(slot.getSoundId()), slot.getColor()));
        }

        entity.setSlots(slots);
        return entity;
    }

    private SoundboardTrackDTO soundboardFileEntityToDTO (SoundboardTrack entity) {
        SoundboardTrackDTO dto = new SoundboardTrackDTO();
        dto.setId(entity.getId());
        dto.setTitle(entity.getTitle());
        dto.setFilepath(entity.getFileName());
        dto.setArtist(null);
        return dto;
    }

}

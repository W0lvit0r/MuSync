package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.entities.AmbienceGroup;
import org.wolvitor.MuSync.entities.AmbienceSlot;
import org.wolvitor.MuSync.entities.AmbienceTrack;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceTrackDTO;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceGroupSendDTO;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceGroupWriteDTO;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceSlotSendDTO;
import org.wolvitor.dtos.MuSync.Ambience.AmbienceSlotWriteDTO;
import org.wolvitor.MuSync.repos.AmbienceGroupRepository;
import org.wolvitor.common.services.CampaignService;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AmbienceGroupService {

    @Autowired
    private final AmbienceGroupRepository ambienceGroupRepository;

    @Autowired
    private final AmbienceService ambienceService;

    @Autowired
    private final CampaignService campaignService;

    public List<AmbienceGroupSendDTO> getAllAmbienceGroupOfCampaign(Long campaignid) {
        List<AmbienceGroup> entities = ambienceGroupRepository.findByCampaignId(campaignid);
        List<AmbienceGroupSendDTO> dtos = new ArrayList<>();

        for(AmbienceGroup ambienceGroup : entities) {
            dtos.add(entityToSendDTO(ambienceGroup));
        }

        return dtos;
    }

    public AmbienceGroupSendDTO getAmbienceGroupById(Long id) {
        return entityToSendDTO(ambienceGroupRepository.findById(id).orElse(null));
    }

    public AmbienceGroupSendDTO saveAmbienceGroup(AmbienceGroupWriteDTO dto, Long campaignId) {
        return entityToSendDTO(ambienceGroupRepository.save(writeDTOToEntity(dto, campaignId)));
    }

    public AmbienceGroupSendDTO updateAmbienceGroup(AmbienceGroupWriteDTO dto, Long ambienceGroupId) {
        AmbienceGroup original = ambienceGroupRepository.findById(ambienceGroupId).orElseThrow();

        //update Name
        original.setTitle(dto.getName());

        //Update Slots
        List<AmbienceSlot> existing = original.getSlots();
        existing.clear();  // Hibernate tracks deletions

        for(AmbienceSlotWriteDTO slotDTO : dto.getSlots()) {
            if(slotDTO.getSoundId() != null) {
                AmbienceSlot slot = new AmbienceSlot(
                        slotDTO.getRelativeId(),
                        slotDTO.getLabel(),
                        ambienceService.findById(slotDTO.getSoundId()),
                        slotDTO.getColor()
                );
                slot.setGroup(original); // important!
                existing.add(slot);      // Hibernate tracks additions
            }
        }

        return entityToSendDTO(ambienceGroupRepository.save(original));
    }

    public void deleteAmbienceGroupById(Long ambienceGroupId) {
        ambienceGroupRepository.deleteById(ambienceGroupId);
    }

    private AmbienceGroupSendDTO entityToSendDTO (AmbienceGroup entity) {
        AmbienceGroupSendDTO dto = new AmbienceGroupSendDTO();
        dto.setName(entity.getTitle());
        dto.setId(entity.getId());
        List<AmbienceSlotSendDTO> slotDTOs = new ArrayList<>();

        if (entity.getSlots() != null) {
            for (AmbienceSlot slot : entity.getSlots()) {
                AmbienceTrackDTO fileDTO = slot.getSound() != null ? ambienceFileEntityToDTO(slot.getSound()) : null;
                slotDTOs.add(new AmbienceSlotSendDTO(slot.getRelativeId(), slot.getLabel(), fileDTO, slot.getColor()));
            }
        }
        dto.setSlots(slotDTOs);
        return dto;
    }

    private AmbienceGroup writeDTOToEntity (AmbienceGroupWriteDTO dto, Long campaignId) {
        AmbienceGroup entity = new AmbienceGroup();
        entity.setTitle(dto.getName());
        entity.setCampaign(campaignService.getCampaignEntityById(campaignId));
        List<AmbienceSlot> slots = new ArrayList<>();

        for (AmbienceSlotWriteDTO slot : dto.getSlots()) {
            if (slot.getSoundId() == null) {
                continue;
            }
            slots.add(new AmbienceSlot(slot.getRelativeId(), entity, slot.getLabel(), ambienceService.findById(slot.getSoundId()), slot.getColor()));
        }

        entity.setSlots(slots);
        return entity;
    }

    private AmbienceTrackDTO ambienceFileEntityToDTO (AmbienceTrack entity) {
        AmbienceTrackDTO dto = new AmbienceTrackDTO();
        dto.setId(entity.getId());
        dto.setTitle(entity.getTitle());
        dto.setFilepath(entity.getFileName());
        dto.setArtist(null);
        return dto;
    }

}

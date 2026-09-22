package org.wolvitor.Classes.services;

import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;

import java.util.List;

// Feature -> FeatureDTO, shared by the class and subclass DTOs.
public final class FeatureDtoMapper {

    private FeatureDtoMapper() {
    }

    public static FeatureDTO toDto(Feature entity) {
        List<ActionDTO> actions = entity.getActions() == null ? List.of() : entity.getActions().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        List<PassiveDTO> passives = entity.getPassives() == null ? List.of() : entity.getPassives().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        FeatureDTO dto = new FeatureDTO(entity.getId(), entity.getLevel(), entity.getDescription(),
                entity.getMaxUses(), entity.getRegainAt(), actions, passives);
        dto.setName(entity.getName());
        dto.setKind(entity.getKind());
        dto.setOptions(entity.getOptions() == null ? List.of() : entity.getOptions().stream()
                .map(FeatureDtoMapper::toDto)
                .toList());
        dto.setPickCounts(entity.getPickCounts() == null ? List.of() : entity.getPickCounts().stream()
                .map(p -> new PickCountRowDTO(p.getLevel(), p.getPicks()))
                .toList());
        return dto;
    }
}

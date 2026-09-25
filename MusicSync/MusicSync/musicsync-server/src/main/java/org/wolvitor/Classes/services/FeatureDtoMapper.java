package org.wolvitor.Classes.services;

import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.UsesSource;

import java.util.List;

// Feature -> FeatureDTO, shared by the class and subclass DTOs.
public final class FeatureDtoMapper {

    private FeatureDtoMapper() {
    }

    // TEMPORARY bridge (Task 3): the DTO still carries the legacy flat
    // maxUses field. Task 4 replaces this with the real uses-model DTO
    // fields (usesSource/usesFlat/usesAbility/usesPerLevelMultiplier/useRows).
    private static Integer legacyMaxUses(Feature entity) {
        return entity.getUsesSource() == UsesSource.FLAT ? entity.getUsesFlat() : null;
    }

    public static FeatureDTO toDto(Feature entity) {
        List<ActionDTO> actions = entity.getActions() == null ? List.of() : entity.getActions().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        List<PassiveDTO> passives = entity.getPassives() == null ? List.of() : entity.getPassives().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        FeatureDTO dto = new FeatureDTO(entity.getId(), entity.getLevel(), entity.getDescription(),
                legacyMaxUses(entity), entity.getRegainAt(), actions, passives);
        dto.setName(entity.getName());
        dto.setKind(entity.getKind());
        dto.setOptions(entity.getOptions() == null ? List.of() : entity.getOptions().stream()
                .map(FeatureDtoMapper::toDto)
                .toList());
        dto.setPickCounts(entity.getPickCounts() == null ? List.of() : entity.getPickCounts().stream()
                .map(p -> new PickCountRowDTO(p.getLevel(), p.getPicks()))
                .toList());
        dto.setSelectionType(entity.getSelectionType());
        dto.setAbilityPurpose(entity.getAbilityPurpose());
        dto.setAllowRepeat(entity.isAllowRepeat());
        // Read only on an Ability Selection, so class and species trees never
        // load the collection.
        dto.setAbilities(entity.getSelectionType() == SelectionType.ABILITY
                ? entity.getSelectionAbilities().stream().sorted().toList() : List.of());
        dto.setSpellLevel(entity.getSpellLevel());
        // LAZY: the proxy answers getId() without a query.
        dto.setSpellClassId(entity.getSpellClass() == null ? null : entity.getSpellClass().getId());
        return dto;
    }
}

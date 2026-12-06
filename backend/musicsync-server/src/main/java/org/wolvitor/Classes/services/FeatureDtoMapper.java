package org.wolvitor.Classes.services;

import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.dtos.Classes.UseRowDTO;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.UsesSource;

import java.util.List;
import java.util.Objects;

// Feature -> FeatureDTO, shared by the class and subclass DTOs.
public final class FeatureDtoMapper {

    private FeatureDtoMapper() {
    }

    // Legacy read alias until the FE editor-parity epic: only a plain flat
    // count still shows as maxUses. Public (I4): the single shared
    // definition of "legacy shape", also used by
    // CharacterActionService.featureRow/speciesRow/featRow to fill
    // CharacterActionDTO.featureMaxUses -- there must be exactly one place
    // that decides FLAT-and-no-rows means a legacy count, since the two
    // call sites read the same Feature.
    public static Integer legacyMaxUses(Feature entity) {
        return entity.getUsesSource() == UsesSource.FLAT && entity.getUseRows().isEmpty()
                ? entity.getUsesFlat() : null;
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
        dto.setProficiencyCategory(entity.getProficiencyCategory());
        dto.setProficiencyLevel(entity.getProficiencyLevel());
        dto.setClassScope(entity.getClassScope());
        dto.setRequiresProficiency(entity.isRequiresProficiency());
        dto.setSecondProficiencyCategory(entity.getSecondProficiencyCategory());
        dto.setGrantsSavingThrow(entity.isGrantsSavingThrow());
        dto.setRitualOnly(entity.isRitualOnly());
        dto.setAttackRollOnly(entity.isAttackRollOnly());
        dto.setSpellAccess(entity.getSpellAccess());
        dto.setSpellUses(entity.getSpellUses());
        dto.setSpellRegainAt(entity.getSpellRegainAt());
        // Read only on a Proficiency Selection, so other trees never load the collection.
        if (entity.getSelectionType() == SelectionType.PROFICIENCY) {
            dto.setAllowedValues(entity.getAllowedValues().stream()
                    .map(FeatureSelectionValue::getProficiencyValue).filter(Objects::nonNull).toList());
            dto.setAllowedSkillIds(entity.getAllowedValues().stream()
                    .map(FeatureSelectionValue::getSkillDefinition).filter(Objects::nonNull)
                    .map(SkillDefinition::getId).toList());
        }
        dto.setUsesSource(entity.getUsesSource());
        dto.setUsesFlat(entity.getUsesFlat());
        dto.setUsesAbility(entity.getUsesAbility());
        dto.setUsesPerLevelMultiplier(entity.getUsesPerLevelMultiplier());
        dto.setUseRows(entity.getUseRows() == null ? List.of() : entity.getUseRows().stream()
                .map(r -> new UseRowDTO(r.getLevel(), r.getMaxUses()))
                .toList());
        return dto;
    }
}

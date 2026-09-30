package org.wolvitor.Classes.services;

import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ConditionEffectDTO;
import org.wolvitor.dtos.Classes.DamageDTO;
import org.wolvitor.dtos.Classes.DamageScalingRowDTO;
import org.wolvitor.dtos.Classes.EffectDTO;
import org.wolvitor.dtos.Classes.ModificationEffectDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.ProficiencyEffectDTO;
import org.wolvitor.dtos.Classes.SpellEffectDTO;
import org.wolvitor.enums.EffectType;

import java.util.ArrayList;
import java.util.List;

// DTO mapping for Actions, Damages, Passives and Effects, shared by class
// Features and catalog items. Moved unchanged from ClassManagementService.
public final class AbilityDtoMapper {

    private AbilityDtoMapper() {
    }

    public static PassiveDTO toDto(Passive entity) {
        List<EffectDTO> effects = new ArrayList<>();
        if (entity.getModificationEffects() != null) {
            entity.getModificationEffects().forEach(e -> effects.add(toDto(e)));
        }
        if (entity.getConditionEffects() != null) {
            entity.getConditionEffects().forEach(e -> effects.add(toDto(e)));
        }
        if (entity.getSpellEffects() != null) {
            entity.getSpellEffects().forEach(e -> effects.add(toDto(e)));
        }
        if (entity.getProficiencyEffects() != null) {
            entity.getProficiencyEffects().forEach(e -> effects.add(toDto(e)));
        }
        PassiveDTO dto = new PassiveDTO(entity.getId(), entity.getName(), entity.getDescription(), effects);
        dto.setRequiresAttunement(entity.isRequiresAttunement());
        return dto;
    }

    public static ProficiencyEffectDTO toDto(ProficiencyEffect entity) {
        ProficiencyEffectDTO dto = new ProficiencyEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.PROFICIENCY);
        dto.setCategory(entity.getCategory());
        dto.setValue(entity.getValue());
        dto.setSkillDefinitionId(entity.getSkillDefinition() == null ? null : entity.getSkillDefinition().getId());
        dto.setLevel(entity.getLevel());
        dto.setFirstClassOnly(entity.isFirstClassOnly());
        return dto;
    }

    public static ModificationEffectDTO toDto(ModificationEffect entity) {
        ModificationEffectDTO dto = new ModificationEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.MODIFICATION);
        dto.setTargetType(entity.getTargetType());
        dto.setAdjustableValue(entity.getAdjustableValue());
        dto.setSkillDefinitionId(entity.getSkillDefinition() == null ? null : entity.getSkillDefinition().getId());
        dto.setSavingThrowAbility(entity.getSavingThrowAbility());
        dto.setSpeedType(entity.getSpeedType());
        dto.setSenseType(entity.getSenseType());
        dto.setType(entity.getType());
        dto.setValueSource(entity.getValueSource());
        dto.setFlatValue(entity.getFlatValue());
        dto.setSourceAbility(entity.getSourceAbility());
        dto.setLabel(entity.getLabel());
        return dto;
    }

    public static ConditionEffectDTO toDto(ConditionEffect entity) {
        ConditionEffectDTO dto = new ConditionEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.CONDITION);
        dto.setCondition(entity.getCondition());
        dto.setMode(entity.getMode());
        return dto;
    }

    public static SpellEffectDTO toDto(SpellEffect entity) {
        SpellEffectDTO dto = new SpellEffectDTO();
        dto.setId(entity.getId());
        dto.setEffectType(EffectType.SPELL);
        dto.setSpellId(entity.getSpell() == null ? null : entity.getSpell().getId());
        dto.setAccessType(entity.getAccessType());
        dto.setMaxUses(entity.getMaxUses());
        dto.setRegainAt(entity.getRegainAt());
        dto.setUseCost(entity.getUseCost());
        return dto;
    }

    public static ActionDTO toDto(Action entity) {
        List<DamageDTO> damages = entity.getDamages() == null ? List.of() : entity.getDamages().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        Long parentActionId = entity.getParentAction() == null ? null : entity.getParentAction().getId();
        ActionDTO dto = new ActionDTO(entity.getId(), entity.getActionType(), entity.isAttack(), entity.getDescription(),
                parentActionId, entity.getMainAbility(), entity.getRange(), entity.getDurationAmount(), entity.getDurationUnit(), damages);
        dto.setRequiresAttunement(entity.isRequiresAttunement());
        dto.setAttackModifier(entity.getAttackModifier());
        dto.setWeaponAttack(entity.isWeaponAttack());
        dto.setName(entity.getName());
        dto.setUseCost(entity.getUseCost());
        return dto;
    }

    public static DamageDTO toDto(Damage entity) {
        List<DamageScalingRowDTO> scalingRows = entity.getScalingRows() == null ? List.of() : entity.getScalingRows().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        DamageDTO dto = new DamageDTO(entity.getId(), entity.getDie(), entity.getAmount(), entity.getBaseDamage(),
                entity.getDamageType());
        // Bonus-damage passthrough (Task 6 fix): these were readable on the
        // request DTO via buildDamages, but never came back on the response
        // DTO -- write-only until now.
        dto.setValueSource(entity.getValueSource());
        dto.setAbilityRef(entity.getAbilityRef());
        dto.setCastQuantity(entity.getCastQuantity());
        dto.setScalingRows(scalingRows);
        return dto;
    }

    private static DamageScalingRowDTO toDto(DamageScalingRow entity) {
        return new DamageScalingRowDTO(entity.getClassLevel(), entity.getAmount(), entity.getDie(), entity.getFlatDamage());
    }
}

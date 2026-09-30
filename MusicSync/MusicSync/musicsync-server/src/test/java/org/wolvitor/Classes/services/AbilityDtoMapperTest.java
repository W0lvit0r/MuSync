package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.DamageDTO;
import org.wolvitor.dtos.Classes.DamageScalingRowDTO;
import org.wolvitor.dtos.Classes.SpellEffectDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AbilityDtoMapperTest {

    @Test
    void theActionsNameIsCarriedOntoTheDto() {
        Action action = new Action(7L, null, ActionType.ACTION, false, "You fly into a rage.", null,
                null, null, null, null, new ArrayList<>());
        action.setName("Rage");

        ActionDTO dto = AbilityDtoMapper.toDto(action);

        assertThat(dto.getName()).isEqualTo("Rage");
        assertThat(dto.getDescription()).isEqualTo("You fly into a rage.");
    }

    // Task 5 review follow-up: useCost was added to both mappings but never
    // asserted on the resulting DTO.
    @Test
    void theActionsUseCostIsCarriedOntoTheDto() {
        Action action = new Action(7L, null, ActionType.ACTION, false, "You fly into a rage.", null,
                null, null, null, null, new ArrayList<>());
        action.setName("Rage");
        action.setUseCost(3);

        ActionDTO dto = AbilityDtoMapper.toDto(action);

        assertThat(dto.getUseCost()).isEqualTo(3);
    }

    @Test
    void theSpellEffectsUseCostIsCarriedOntoTheDto() {
        SpellEffect effect = new SpellEffect();
        effect.setId(9L);
        effect.setAccessType(SpellAccessType.LIMITED);
        effect.setUseCost(3);

        SpellEffectDTO dto = AbilityDtoMapper.toDto(effect);

        assertThat(dto.getUseCost()).isEqualTo(3);
    }

    // Task 6: scalingRows was added to both the entity and DamageDTO --
    // asserted here up front, following the Task 5 review lesson above
    // (mapper additions need assertions, not just a wired-up field).
    @Test
    void theDamagesScalingRowsAreCarriedOntoTheDto() {
        Damage damage = new Damage(5L, null, DamageDie.D6, 1, null, DamageTypes.SLASHING);
        DamageScalingRow row1 = new DamageScalingRow(null, damage, 5, 2, null, null);
        DamageScalingRow row2 = new DamageScalingRow(null, damage, 11, null, DamageDie.D8, null);
        damage.setScalingRows(List.of(row1, row2));

        DamageDTO dto = AbilityDtoMapper.toDto(damage);

        assertThat(dto.getScalingRows()).extracting(DamageScalingRowDTO::getClassLevel)
                .containsExactly(5, 11);
        assertThat(dto.getScalingRows()).extracting(DamageScalingRowDTO::getAmount)
                .containsExactly(2, null);
        assertThat(dto.getScalingRows()).extracting(DamageScalingRowDTO::getDie)
                .containsExactly(null, DamageDie.D8);
    }

    @Test
    void aDamageWithNoScalingRowsMapsToAnEmptyList() {
        Damage damage = new Damage(5L, null, DamageDie.D6, 1, null, DamageTypes.SLASHING);

        DamageDTO dto = AbilityDtoMapper.toDto(damage);

        assertThat(dto.getScalingRows()).isEmpty();
    }

    // Fix report follow-up: valueSource/abilityRef/castQuantity were
    // write-only on the action Damage path -- buildDamages (ActionPassiveRules)
    // set them on the entity from DamageRequestDTO, but AbilityDtoMapper never
    // read them back onto DamageDTO. Non-default values throughout so a
    // silently-dropped field can't hide behind a default/null match.
    @Test
    void theDamagesBonusDamageFieldsAreCarriedOntoTheDto() {
        Damage damage = new Damage(5L, null, DamageDie.D6, 1, null, DamageTypes.SLASHING);
        damage.setValueSource(ValueSource.ABILITY_MODIFIER);
        damage.setAbilityRef(Ability.DEX);
        damage.setCastQuantity(3);

        DamageDTO dto = AbilityDtoMapper.toDto(damage);

        assertThat(dto.getValueSource()).isEqualTo(ValueSource.ABILITY_MODIFIER);
        assertThat(dto.getAbilityRef()).isEqualTo(Ability.DEX);
        assertThat(dto.getCastQuantity()).isEqualTo(3);
    }

    @Test
    void aPassivesProficiencyEffectsComeLastInTheEffectsList() {
        Passive passive = new Passive(1L, null, "Training", "desc", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        SpellEffect spell = new SpellEffect();
        spell.setId(3L);
        spell.setAccessType(SpellAccessType.PERMANENT);
        passive.getSpellEffects().add(spell);
        ProficiencyEffect proficiency = new ProficiencyEffect();
        proficiency.setId(4L);
        proficiency.setCategory(org.wolvitor.enums.ProficiencyCategory.ARMOR);
        proficiency.setValue("HEAVY_ARMOR");
        proficiency.setFirstClassOnly(true);
        passive.getProficiencyEffects().add(proficiency);

        List<org.wolvitor.dtos.Classes.EffectDTO> effects = AbilityDtoMapper.toDto(passive).getEffects();

        assertThat(effects).hasSize(2);
        assertThat(effects.get(0)).isInstanceOf(SpellEffectDTO.class);
        assertThat(effects.get(1)).isInstanceOf(org.wolvitor.dtos.Classes.ProficiencyEffectDTO.class);
        org.wolvitor.dtos.Classes.ProficiencyEffectDTO dto = (org.wolvitor.dtos.Classes.ProficiencyEffectDTO) effects.get(1);
        assertThat(dto.getId()).isEqualTo(4L);
        assertThat(dto.getEffectType()).isEqualTo(org.wolvitor.enums.EffectType.PROFICIENCY);
        assertThat(dto.getCategory()).isEqualTo(org.wolvitor.enums.ProficiencyCategory.ARMOR);
        assertThat(dto.getValue()).isEqualTo("HEAVY_ARMOR");
        assertThat(dto.getSkillDefinitionId()).isNull();
        assertThat(dto.isFirstClassOnly()).isTrue();
    }
}

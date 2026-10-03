package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

// Character creation B2: the proficiency-choice fields of FeatureDtoMapper.toDto.
class FeatureDtoMapperTest {

    private static Feature choice(SelectionType type) {
        Feature feature = new Feature(1L, null, 1, "desc", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName("Choice");
        feature.setKind(FeatureKind.CHOICE);
        feature.setSelectionType(type);
        return feature;
    }

    private static SkillDefinition skill(long id) {
        SkillDefinition skill = new SkillDefinition();
        skill.setId(id);
        return skill;
    }

    @Test
    void aSkillProficiencyChoiceMapsItsAllowedSkillIdsLevelScopeAndFlag() {
        Feature feature = choice(SelectionType.PROFICIENCY);
        feature.setProficiencyCategory(ProficiencyCategory.SKILL);
        feature.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        feature.setClassScope(ClassScope.FIRST_CLASS);
        feature.setRequiresProficiency(true);
        feature.getAllowedValues().add(FeatureSelectionValue.skill(feature, skill(7L)));
        feature.getAllowedValues().add(FeatureSelectionValue.skill(feature, skill(3L)));

        FeatureDTO dto = FeatureDtoMapper.toDto(feature);

        assertThat(dto.getAllowedSkillIds()).containsExactly(7L, 3L);
        assertThat(dto.getAllowedValues()).isEmpty();
        assertThat(dto.getProficiencyLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(dto.getClassScope()).isEqualTo(ClassScope.FIRST_CLASS);
        assertThat(dto.isRequiresProficiency()).isTrue();
    }

    @Test
    void aToolProficiencyChoiceMapsItsAllowedValues() {
        Feature feature = choice(SelectionType.PROFICIENCY);
        feature.setProficiencyCategory(ProficiencyCategory.TOOL);
        feature.getAllowedValues().add(FeatureSelectionValue.value(feature, "LUTE"));
        feature.getAllowedValues().add(FeatureSelectionValue.value(feature, "DRUM"));

        FeatureDTO dto = FeatureDtoMapper.toDto(feature);

        assertThat(dto.getAllowedValues()).containsExactly("LUTE", "DRUM");
        assertThat(dto.getAllowedSkillIds()).isEmpty();
        assertThat(dto.getProficiencyLevel()).isNull();
        assertThat(dto.getClassScope()).isNull();
        assertThat(dto.isRequiresProficiency()).isFalse();
    }

    @Test
    void mapsTheSecondProficiencyCategoryAndTheSavingThrowGrant() {
        Feature proficiency = choice(SelectionType.PROFICIENCY);
        proficiency.setProficiencyCategory(ProficiencyCategory.SKILL);
        proficiency.setSecondProficiencyCategory(ProficiencyCategory.TOOL);
        Feature ability = choice(SelectionType.ABILITY);
        ability.setGrantsSavingThrow(true);

        FeatureDTO proficiencyDto = FeatureDtoMapper.toDto(proficiency);
        FeatureDTO abilityDto = FeatureDtoMapper.toDto(ability);

        assertThat(proficiencyDto.getSecondProficiencyCategory()).isEqualTo(ProficiencyCategory.TOOL);
        assertThat(proficiencyDto.isGrantsSavingThrow()).isFalse();
        assertThat(abilityDto.getSecondProficiencyCategory()).isNull();
        assertThat(abilityDto.isGrantsSavingThrow()).isTrue();
    }

    @Test
    void mapsTheSpellChoiceSettings() {
        Feature spells = choice(SelectionType.SPELLS);
        spells.setRitualOnly(true);
        spells.setAttackRollOnly(true);
        spells.setSpellAccess(SpellChoiceAccess.LIMITED);
        spells.setSpellUses(2);
        spells.setSpellRegainAt(RegainAt.LONG_REST);

        FeatureDTO dto = FeatureDtoMapper.toDto(spells);
        FeatureDTO plain = FeatureDtoMapper.toDto(choice(SelectionType.SPELLS));

        assertThat(dto.isRitualOnly()).isTrue();
        assertThat(dto.isAttackRollOnly()).isTrue();
        assertThat(dto.getSpellAccess()).isEqualTo(SpellChoiceAccess.LIMITED);
        assertThat(dto.getSpellUses()).isEqualTo(2);
        assertThat(dto.getSpellRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(plain.isRitualOnly()).isFalse();
        assertThat(plain.isAttackRollOnly()).isFalse();
        assertThat(plain.getSpellAccess()).isNull();
        assertThat(plain.getSpellUses()).isNull();
        assertThat(plain.getSpellRegainAt()).isNull();
    }

    @Test
    void anyOtherFeatureMapsEmptyListsWithoutReadingTheAllowedList() {
        Feature plain = spy(choice(SelectionType.OPTIONS));
        Feature granted = spy(new Feature(2L, null, 1, "desc", null, null, new ArrayList<>(), new ArrayList<>()));

        FeatureDTO optionsDto = FeatureDtoMapper.toDto(plain);
        FeatureDTO grantedDto = FeatureDtoMapper.toDto(granted);

        assertThat(optionsDto.getAllowedValues()).isEmpty();
        assertThat(optionsDto.getAllowedSkillIds()).isEmpty();
        assertThat(grantedDto.getAllowedValues()).isEmpty();
        assertThat(grantedDto.getAllowedSkillIds()).isEmpty();
        verify(plain, never()).getAllowedValues();
        verify(granted, never()).getAllowedValues();
    }
}

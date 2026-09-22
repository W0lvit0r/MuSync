package org.wolvitor.Classes.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BarbarianClassSeederTest {

    @Mock
    private CharacterClassRepository characterClassRepository;
    @Mock
    private FeatureRepository featureRepository;
    @Mock
    private ActionRepository actionRepository;
    @Mock
    private PassiveRepository passiveRepository;
    @Mock
    private ModificationEffectRepository modificationEffectRepository;

    private BarbarianClassSeeder seeder() {
        return new BarbarianClassSeeder(characterClassRepository, featureRepository, actionRepository,
                passiveRepository, modificationEffectRepository);
    }

    @Test
    void skipsSeedingIfCampaignAlreadyHasABarbarian() {
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "barbarian")).thenReturn(Optional.of(new CharacterClass()));

        seeder().seedForCampaign(1L);

        verify(characterClassRepository, never()).save(any(CharacterClass.class));
    }

    @Test
    void seedsFiveFeaturesAcrossLevelsOneThroughFive() {
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> {
            CharacterClass c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder().seedForCampaign(1L);

        ArgumentCaptor<Feature> featureCaptor = ArgumentCaptor.forClass(Feature.class);
        verify(featureRepository, times(6)).save(featureCaptor.capture());
        List<Feature> saved = featureCaptor.getAllValues();
        assertThat(saved.stream().map(Feature::getDescription)).contains(
                "Rage", "Unarmored Defense", "Danger Sense", "Extra Attack", "Fast Movement");
        assertThat(saved.stream().map(Feature::getName)).contains(
                "Rage", "Unarmored Defense", "Danger Sense", "Extra Attack", "Fast Movement", "Primal Path");
        assertThat(saved.stream().filter(f -> f.getLevel() == 1)).hasSize(2);
        assertThat(saved.stream().filter(f -> f.getLevel() == 5)).hasSize(2);
        assertThat(saved.stream().filter(f -> f.getLevel() == 3)).hasSize(1);
    }

    @Test
    void seedsExactlyOneActionForRageAndNoActionsForThePassiveFeatures() {
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> {
            CharacterClass c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder().seedForCampaign(1L);

        ArgumentCaptor<Action> actionCaptor = ArgumentCaptor.forClass(Action.class);
        verify(actionRepository, times(1)).save(actionCaptor.capture());
        Action rageAction = actionCaptor.getValue();
        assertThat(rageAction.getDescription()).isEqualTo("Rage");
        assertThat(rageAction.getName()).isEqualTo("Rage");
        assertThat(rageAction.isAttack()).isFalse();
        assertThat(rageAction.getFeature().getRegainAt()).isEqualTo(RegainAt.LONG_REST);
    }

    @Test
    void seedsOnePassiveWithThreeModificationEffectsForUnarmoredDefense() {
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> {
            CharacterClass c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder().seedForCampaign(1L);

        ArgumentCaptor<Passive> passiveCaptor = ArgumentCaptor.forClass(Passive.class);
        verify(passiveRepository, times(1)).save(passiveCaptor.capture());
        assertThat(passiveCaptor.getValue().getName()).isEqualTo("Unarmored Defense");
        assertThat(passiveCaptor.getValue().getFeature().getDescription()).isEqualTo("Unarmored Defense");

        ArgumentCaptor<ModificationEffect> effectCaptor = ArgumentCaptor.forClass(ModificationEffect.class);
        verify(modificationEffectRepository, times(3)).save(effectCaptor.capture());
        List<ModificationEffect> effects = effectCaptor.getAllValues();
        assertThat(effects).allMatch(e -> e.getAdjustableValue() == AdjustableValue.ARMOR_CLASS);
        assertThat(effects).extracting(ModificationEffect::getType)
                .containsExactly(ModificationType.SET_BASE, ModificationType.BONUS, ModificationType.BONUS);
        assertThat(effects).extracting(ModificationEffect::getValueSource)
                .containsExactly(ValueSource.FLAT, ValueSource.ABILITY_MODIFIER, ValueSource.ABILITY_MODIFIER);
        assertThat(effects.get(0).getFlatValue()).isEqualTo(10);
        assertThat(effects.get(1).getSourceAbility()).isEqualTo(Ability.DEX);
        assertThat(effects.get(2).getSourceAbility()).isEqualTo(Ability.CON);
    }

    @Test
    void seedingTwiceDoesNotDuplicateThePassiveOrItsEffects() {
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "barbarian")).thenReturn(Optional.of(new CharacterClass()));

        seeder().seedForCampaign(1L);

        verify(passiveRepository, never()).save(any(Passive.class));
        verify(modificationEffectRepository, never()).save(any(ModificationEffect.class));
    }

    // D1/D8: with the global Barbarian seeded, the per-campaign class may
    // not reuse its name -- it becomes "Barbarian (Homebrew)", replaces the
    // global and copies its rules.
    @Test
    void withASeededGlobalTheClassIsBarbarianHomebrewAndReplacesTheGlobal() {
        CharacterClass global = globalBarbarian();
        when(characterClassRepository.findBySourceKey("barbarian")).thenReturn(Optional.of(global));
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 99L)).thenReturn(Optional.empty());
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "barbarian (homebrew)")).thenReturn(Optional.empty());
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder().seedForCampaign(1L);

        ArgumentCaptor<CharacterClass> captor = ArgumentCaptor.forClass(CharacterClass.class);
        verify(characterClassRepository).save(captor.capture());
        CharacterClass saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Barbarian (Homebrew)");
        assertThat(saved.getCampaignId()).isEqualTo(1L);
        assertThat(saved.getReplacesClass()).isSameAs(global);
        assertThat(saved.getHitDie()).isEqualTo(Die.D12);
        assertThat(saved.getMainAbilities()).containsExactly(Ability.STR);
    }

    @Test
    void withASeededGlobalASecondCallAddsNothing() {
        when(characterClassRepository.findBySourceKey("barbarian")).thenReturn(Optional.of(globalBarbarian()));
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 99L))
                .thenReturn(Optional.of(new CharacterClass(5L, 1L, "Barbarian (Homebrew)", new ArrayList<>())));

        seeder().seedForCampaign(1L);

        verify(characterClassRepository, never()).save(any(CharacterClass.class));
        verifyNoInteractions(featureRepository, passiveRepository, modificationEffectRepository);
    }

    @Test
    void newBarbarianHomebrewHasExactlyOneSubclassSelectionFeatureAtLevel3() {
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> {
            CharacterClass c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder().seedForCampaign(1L);

        ArgumentCaptor<Feature> featureCaptor = ArgumentCaptor.forClass(Feature.class);
        verify(featureRepository, atLeastOnce()).save(featureCaptor.capture());
        List<Feature> saved = featureCaptor.getAllValues();
        List<Feature> selections = saved.stream()
                .filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION)
                .toList();
        assertThat(selections).hasSize(1);
        assertThat(selections.get(0).getName()).isEqualTo("Primal Path");
        assertThat(selections.get(0).getLevel()).isEqualTo(3);
    }

    @Test
    void seedingTwiceDoesNotDuplicateThePrimalPathFeature() {
        // Global present, first call creates "Barbarian (Homebrew)" replacing
        // it; second call finds that replacement already exists and returns
        // early (D1/D8's idempotence check), so no second Primal Path save.
        CharacterClass global = globalBarbarian();
        when(characterClassRepository.findBySourceKey("barbarian")).thenReturn(Optional.of(global));
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 99L))
                .thenReturn(Optional.empty(), Optional.of(new CharacterClass(1L, 1L, "Barbarian (Homebrew)", new ArrayList<>())));
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "barbarian (homebrew)")).thenReturn(Optional.empty());
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> {
            CharacterClass c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        seeder().seedForCampaign(1L);
        seeder().seedForCampaign(1L);

        ArgumentCaptor<Feature> featureCaptor = ArgumentCaptor.forClass(Feature.class);
        verify(featureRepository, times(6)).save(featureCaptor.capture());
        List<Feature> saved = featureCaptor.getAllValues();
        List<Feature> selections = saved.stream()
                .filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION)
                .toList();
        assertThat(selections).hasSize(1);
    }

    private static CharacterClass globalBarbarian() {
        CharacterClass global = new CharacterClass(99L, null, "Barbarian", new ArrayList<>());
        global.setSourceKey("barbarian");
        global.setHitDie(Die.D12);
        global.getMainAbilities().add(Ability.STR);
        return global;
    }
}

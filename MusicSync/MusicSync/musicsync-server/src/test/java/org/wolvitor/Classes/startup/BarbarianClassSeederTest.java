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
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.ValueSource;

import java.util.List;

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
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(true);

        seeder().seedForCampaign(1L);

        verify(characterClassRepository, never()).save(any(CharacterClass.class));
    }

    @Test
    void seedsFiveFeaturesAcrossLevelsOneThroughFive() {
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(false);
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
        verify(featureRepository, times(5)).save(featureCaptor.capture());
        List<Feature> saved = featureCaptor.getAllValues();
        assertThat(saved.stream().map(Feature::getDescription)).contains(
                "Rage", "Unarmored Defense", "Danger Sense", "Extra Attack", "Fast Movement");
        assertThat(saved.stream().map(Feature::getName)).contains(
                "Rage", "Unarmored Defense", "Danger Sense", "Extra Attack", "Fast Movement");
        assertThat(saved.stream().filter(f -> f.getLevel() == 1)).hasSize(2);
        assertThat(saved.stream().filter(f -> f.getLevel() == 5)).hasSize(2);
    }

    @Test
    void seedsExactlyOneActionForRageAndNoActionsForThePassiveFeatures() {
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(false);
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
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(false);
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
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(true);

        seeder().seedForCampaign(1L);

        verify(passiveRepository, never()).save(any(Passive.class));
        verify(modificationEffectRepository, never()).save(any(ModificationEffect.class));
    }
}

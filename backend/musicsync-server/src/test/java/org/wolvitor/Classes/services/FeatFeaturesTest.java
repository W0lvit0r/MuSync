package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

// FeatFeatures: which Selections count and which parts reach the sheet
// (feats D11, D18; A4).
class FeatFeaturesTest {

    private static Feature part(long id, FeatureKind kind, String name) {
        Feature feature = new Feature(id, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setKind(kind);
        feature.setName(name);
        return feature;
    }

    private static Feature top(Feat feat, Feature feature) {
        feature.setFeat(feat);
        feat.getFeatures().add(feature);
        return feature;
    }

    private static Feature under(Feature parent, Feature child) {
        child.setParentFeature(parent);
        parent.getOptions().add(child);
        return child;
    }

    private static Feature selection(long id, String name, SelectionType type, int picks) {
        Feature selection = part(id, FeatureKind.CHOICE, name);
        selection.setSelectionType(type);
        selection.getPickCounts().add(new FeaturePickCount(null, selection, 1, picks));
        return selection;
    }

    // Magic Initiate: Spell List (Wizard picked, Cleric not), each option with
    // a nested Selection; a granted part; an unpicked nested option.
    private final Feat feat = new Feat(1L, null, "Magic Initiate");
    private final Feature spark = top(feat, part(10L, FeatureKind.GRANTED, "Spark"));
    private final Feature spellList = top(feat, selection(11L, "Spell List", SelectionType.OPTIONS, 1));
    private final Feature wizard = under(spellList, part(12L, FeatureKind.OPTION, "Wizard"));
    private final Feature cleric = under(spellList, part(13L, FeatureKind.OPTION, "Cleric"));
    private final Feature wizardAbility = under(wizard, selection(14L, "Spellcasting Ability", SelectionType.ABILITY, 1));
    private final Feature focus = under(wizard, selection(15L, "Focus", SelectionType.OPTIONS, 1));
    private final Feature staff = under(focus, part(16L, FeatureKind.OPTION, "Staff"));
    private final Feature orb = under(focus, part(17L, FeatureKind.OPTION, "Orb"));
    private final Feature clericAbility = under(cleric, selection(18L, "Cleric Ability", SelectionType.ABILITY, 1));

    private CharacterFeat rowWith(Feature... pickedOptions) {
        CharacterFeat row = new CharacterFeat(100L, new Character(), feat.getName(), feat, 0);
        for (Feature option : pickedOptions) {
            row.getPicks().add(CharacterFeatPick.option(row, option.getParentFeature(), option));
        }
        return row;
    }

    @Test
    void activeSelectionsAreTheFeatsOwnAndThoseUnderPickedOptions() { // D11 [mutate]
        assertThat(FeatFeatures.activeSelections(rowWith(wizard)))
                .containsExactly(spellList, wizardAbility, focus);
        assertThat(FeatFeatures.activeSelections(rowWith()))
                .containsExactly(spellList);
    }

    @Test
    void theSheetGetsGrantedPartsAndPickedOptionsWhoseSelectionIsActive() { // D18, A4 [mutate]
        // Orb is picked, but it sits under Wizard's Focus while Wizard isn't
        // picked, so it doesn't count (D11).
        assertThat(FeatFeatures.grantedFeatures(rowWith(cleric, orb)).toList())
                .containsExactly(spark, cleric);
        assertThat(FeatFeatures.grantedFeatures(rowWith(wizard, staff)).toList())
                .containsExactly(spark, wizard, staff);
    }

    @Test
    void anUnlinkedRowHasNothing() {
        CharacterFeat unlinked = new CharacterFeat(101L, new Character(), "Halfling Origin", null, 1);

        assertThat(FeatFeatures.activeSelections(unlinked)).isEmpty();
        assertThat(FeatFeatures.grantedFeatures(unlinked)).isEmpty();
    }

    @Test
    void picksNeededAndTheSpellcastingSelection() { // D8, D14
        wizardAbility.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        clericAbility.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        wizardAbility.getSelectionAbilities().add(Ability.INT);

        assertThat(FeatFeatures.picksNeeded(spellList)).isEqualTo(1);
        assertThat(FeatFeatures.picksNeeded(spark)).isZero();
        assertThat(FeatFeatures.isSpellcastingSelection(wizardAbility)).isTrue();
        assertThat(FeatFeatures.isSpellcastingSelection(clericAbility)).isFalse();
        assertThat(FeatFeatures.isSpellcastingSelection(spellList)).isFalse();
    }
}

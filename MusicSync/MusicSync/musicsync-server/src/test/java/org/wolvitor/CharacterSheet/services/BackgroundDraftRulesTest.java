package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Owner;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Source;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.character;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.featSkillPick;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.grant;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.grants;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillDefinition;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillGrant;

// Part C2 P5: which of a background's fixed grants are duplicates.
class BackgroundDraftRulesTest {

    private static final String TOOL = "SMITHS_TOOLS";

    private final SkillDefinition insight = skill(1L, "Insight");
    private final SkillDefinition religion = skill(2L, "Religion");

    private static SkillDefinition skill(long id, String name) {
        SkillDefinition def = skillDefinition(name, Ability.WIS);
        def.setId(id);
        return def;
    }

    private static Background backgroundWith(Feature... parts) {
        Background background = new Background();
        background.setName("Acolyte");
        background.setFeatures(new ArrayList<>(List.of(parts)));
        return background;
    }

    private Background grantingInsightAndTool() {
        return backgroundWith(feature("Skills", 1, grants("Skills",
                skillGrant(insight, ProficencyLevel.FULL), skillGrant(religion, ProficencyLevel.FULL),
                grant(ProficiencyCategory.TOOL, TOOL, false))));
    }

    private static Source classSource(Feature... features) {
        return new Source(Owner.CLASS, "Fighter", List.of(features), 3, true);
    }

    private static Source speciesSource(Feature... features) {
        return new Source(Owner.SPECIES, "Dwarf", List.of(features), 3, false);
    }

    private static PickDraftDTO skillPick(Feature selection, Long... skillIds) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(selection.getId());
        pick.setSkillIds(List.of(skillIds));
        return pick;
    }

    private static Feature skillChoice(long id) {
        Feature selection = pickCount(choice("Skills", id, 1, SelectionType.PROFICIENCY), 1, 2);
        selection.setProficiencyCategory(ProficiencyCategory.SKILL);
        return selection;
    }

    private BackgroundDraftRules.Duplicates duplicates(List<Source> sources, PickIndex picks,
                                                       BackgroundDraftRules.Held feats, Background background) {
        return BackgroundDraftRules.duplicates(sources, picks, feats, background);
    }

    @Test
    void aClassGrantIsADuplicate() {
        Feature granted = feature("Training", 1, grants("Training", skillGrant(insight, ProficencyLevel.FULL)));

        var result = duplicates(List.of(classSource(granted)), PickIndex.EMPTY, BackgroundDraftRules.Held.NONE,
                grantingInsightAndTool());

        assertThat(result.skills()).containsExactly(insight.getId());
        assertThat(result.tools()).isEmpty();
    }

    @Test
    void anExpertiseGrantIsADuplicate() {
        Feature granted = feature("Training", 1, grants("Training", skillGrant(insight, ProficencyLevel.EXPERTISE)));

        var result = duplicates(List.of(classSource(granted)), PickIndex.EMPTY, BackgroundDraftRules.Held.NONE,
                grantingInsightAndTool());

        assertThat(result.skills()).containsExactly(insight.getId());
    }

    @Test
    void aHalfGrantIsNoDuplicate() {
        Feature granted = feature("Training", 1, grants("Training", skillGrant(insight, ProficencyLevel.HALF)));

        var result = duplicates(List.of(classSource(granted)), PickIndex.EMPTY, BackgroundDraftRules.Held.NONE,
                grantingInsightAndTool());

        assertThat(result.skills()).isEmpty();
    }

    @Test
    void aFirstClassOnlyGrantOfALaterClassIsNoDuplicate() {
        Feature granted = feature("Training", 1, grants("Training", grant(ProficiencyCategory.TOOL, TOOL, true)));

        var later = duplicates(List.of(new Source(Owner.CLASS, "Fighter", List.of(granted), 3, false)),
                PickIndex.EMPTY, BackgroundDraftRules.Held.NONE, grantingInsightAndTool());
        var first = duplicates(List.of(classSource(granted)),
                PickIndex.EMPTY, BackgroundDraftRules.Held.NONE, grantingInsightAndTool());

        assertThat(later.tools()).isEmpty();
        assertThat(first.tools()).containsExactly(TOOL);
    }

    @Test
    void aClassPickIsADuplicate() {
        Feature selection = skillChoice(10L);

        var result = duplicates(List.of(classSource(selection)),
                PickIndex.ofDraft(List.of(skillPick(selection, insight.getId()))),
                BackgroundDraftRules.Held.NONE, grantingInsightAndTool());

        assertThat(result.skills()).containsExactly(insight.getId());
    }

    @Test
    void aPickOfAChoiceNotReachedIsNoDuplicate() {
        Feature selection = pickCount(choice("Skills", 10L, 9, SelectionType.PROFICIENCY), 9, 2);
        selection.setProficiencyCategory(ProficiencyCategory.SKILL);

        var result = duplicates(List.of(classSource(selection)),
                PickIndex.ofDraft(List.of(skillPick(selection, insight.getId()))),
                BackgroundDraftRules.Held.NONE, grantingInsightAndTool());

        assertThat(result.skills()).isEmpty();
    }

    @Test
    void aFeatPickIsADuplicate() {
        Feature selection = skillChoice(20L);
        Character c = character();
        CharacterFeat row = feat(c, "Skilled", selection);
        featSkillPick(row, selection, insight);

        var result = duplicates(List.of(), PickIndex.EMPTY, BackgroundDraftRules.storedFeats(List.of(row)),
                grantingInsightAndTool());

        assertThat(result.skills()).containsExactly(insight.getId());
    }

    @Test
    void aDraftFeatsPickAndGrantAreDuplicates() {
        Feature selection = skillChoice(20L);
        Feature granted = feature("Forge", 1, grants("Forge", grant(ProficiencyCategory.TOOL, TOOL, false)));
        Feat feat = new Feat();
        feat.setName("Skilled");
        feat.setFeatures(new ArrayList<>(List.of(selection, granted)));

        var result = duplicates(List.of(), PickIndex.EMPTY,
                BackgroundDraftRules.draftFeat(feat, PickIndex.ofDraft(List.of(skillPick(selection, insight.getId())))),
                grantingInsightAndTool());

        assertThat(result.skills()).containsExactly(insight.getId());
        assertThat(result.tools()).containsExactly(TOOL);
    }

    @Test
    void aSpeciesToolGrantIsADuplicate() {
        Feature granted = feature("Dwarven Tools", 1, grants("Tools", grant(ProficiencyCategory.TOOL, TOOL, false)));

        var result = duplicates(List.of(speciesSource(granted)), PickIndex.EMPTY, BackgroundDraftRules.Held.NONE,
                grantingInsightAndTool());

        assertThat(result.tools()).containsExactly(TOOL);
        assertThat(result.skills()).isEmpty();
    }

    // W1: a stored PDF proficiency is no source; nothing here reads the character's rows.
    @Test
    void pdfProficienciesAreNotDuplicates() {
        var result = duplicates(CharacterChoices.sources(List.of(), null, 1), PickIndex.EMPTY,
                BackgroundDraftRules.Held.NONE, grantingInsightAndTool());

        assertThat(result.skills()).isEmpty();
        assertThat(result.tools()).isEmpty();
    }

    @Test
    void itsOwnChoicePicksAreNotDuplicates() {
        Feature ownChoice = skillChoice(30L);
        Background background = backgroundWith(
                feature("Skills", 1, grants("Skills", skillGrant(insight, ProficencyLevel.FULL))), ownChoice);
        Source own = new Source(Owner.BACKGROUND, background.getName(), background.getFeatures(), 3, false);

        var result = duplicates(List.of(own), PickIndex.ofDraft(List.of(skillPick(ownChoice, insight.getId()))),
                BackgroundDraftRules.Held.NONE, background);

        assertThat(result.skills()).isEmpty();
    }

    // Only a fixed grant of the background can be a duplicate: its own choice is the player's to make.
    @Test
    void aClassGrantEqualToAPickOfItsChoiceIsNoDuplicate() {
        Feature ownChoice = skillChoice(30L);
        Background background = backgroundWith(ownChoice);
        Feature granted = feature("Training", 1, grants("Training", skillGrant(insight, ProficencyLevel.FULL)));

        var result = duplicates(List.of(classSource(granted)),
                PickIndex.ofDraft(List.of(skillPick(ownChoice, insight.getId()))),
                BackgroundDraftRules.Held.NONE, background);

        assertThat(result.skills()).isEmpty();
    }

    @Test
    void expertiseOnlyPickIsNotADuplicate() {
        Feature expertise = skillChoice(40L);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);
        Character c = character();
        Feature featExpertise = skillChoice(41L);
        featExpertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        featExpertise.setRequiresProficiency(true);
        CharacterFeat row = feat(c, "Skill Expert", featExpertise);
        featSkillPick(row, featExpertise, insight);

        var result = duplicates(List.of(classSource(expertise)),
                PickIndex.ofDraft(List.of(skillPick(expertise, insight.getId()))),
                BackgroundDraftRules.storedFeats(List.of(row)), grantingInsightAndTool());

        assertThat(result.skills()).isEmpty();
    }

    @Test
    void anExpertisePickThatGrantsTheProficiencyIsADuplicate() {
        Feature expertise = skillChoice(40L);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(false);

        var result = duplicates(List.of(classSource(expertise)),
                PickIndex.ofDraft(List.of(skillPick(expertise, insight.getId()))),
                BackgroundDraftRules.Held.NONE, grantingInsightAndTool());

        assertThat(result.skills()).containsExactly(insight.getId());
    }

    @Test
    void languagesAreNeverDuplicates() {
        Feature classLanguage = feature("Tongue", 1, grants("Tongue", grant(ProficiencyCategory.LANGUAGE, "ELVISH", false)));
        Background background = backgroundWith(
                feature("Languages", 1, grants("Languages", grant(ProficiencyCategory.LANGUAGE, "ELVISH", false))));

        var result = duplicates(List.of(classSource(classLanguage)), PickIndex.EMPTY,
                BackgroundDraftRules.Held.NONE, background);

        assertThat(result.skills()).isEmpty();
        assertThat(result.tools()).isEmpty();
    }
}

package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Owner;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Source;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Character creation B2b: the structural rules of a draft's feats.
@DataJpaTest
@Import({CharacterFeatValidator.class, FeatCatalog.class, SpellChoiceRules.class, ClassSpellLists.class})
class CharacterFeatValidatorTest {

    private static final Long CAMPAIGN = 1L;
    private static final Long OTHER_CAMPAIGN = 2L;

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterFeatValidator validator;

    private SkillDefinition athletics;
    private SkillDefinition stealth;
    private SkillDefinition customSkill;

    private CharacterClass fighter;
    private Feature fightingStyle;
    private Feature abilityScoreImprovement;
    private Feature asiFeatOption;
    private Feature asiFeat;
    private Species variantHuman;
    private Feature vhFeat;

    private Feat alert;
    private Feat resilient;
    private Feature resilientAbility;
    private Feat skilled;
    private Feature skilledPicks;
    private Feat elementalAdept;
    private Feat athlete;
    private Feature athleteAbility;
    private Feat magicInitiate;
    private Feature magicClass;
    private Feature bardOption;
    private Feature wizardOption;
    private Feature bardCantrips;
    private Feature bardSpells;
    private Feature bardSpellcasting;
    // B3a: a spellcasting ability the player picks among three.
    private Feat feyTouched;
    private Feature feyCasting;
    private Spell viciousMockery;
    private Spell light;
    private Spell healingWord;
    private Spell fireBolt;
    // An OPTIONS choice whose options each nest a "+1" choice.
    private Feat adaptable;
    private Feature adaptableChoice;
    private Feature bodyOption;
    private Feature mindOption;
    private Feature mindAbility;
    private Feat foreignHomebrew;

    @BeforeEach
    void seed() {
        athletics = persistSkill("Athletics", Ability.STR, Set.of(CharacterSheetView.COMBAT));
        stealth = persistSkill("Stealth", Ability.DEX, Set.of(CharacterSheetView.EXPLORATION));
        customSkill = persistSkill("Basket Weaving", Ability.DEX, Set.of());

        fighter = new CharacterClass(null, null, "Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);
        fightingStyle = topChoice(fighter, "Fighting Style", 1, SelectionType.OPTIONS, 1);
        option(fightingStyle, "Defense");
        // The real Ability Score Improvement shape.
        abilityScoreImprovement = topChoice(fighter, "Ability Score Improvement", 4, SelectionType.OPTIONS, 1);
        scoreIncrease(nestedChoice(option(abilityScoreImprovement, "Ability Score Increase"), "Scores",
                SelectionType.ABILITY, 2), Ability.values()).setAllowRepeat(true);
        asiFeatOption = option(abilityScoreImprovement, "Feat");
        asiFeat = nestedChoice(asiFeatOption, "Feat", SelectionType.FEAT, 1);
        fighter.getFeatures().forEach(entityManager::persist);

        variantHuman = entityManager.persist(new Species(null, null, null, "Variant Human"));
        vhFeat = topChoice(variantHuman, "Feat", 1, SelectionType.FEAT, 1);
        variantHuman.getFeatures().forEach(entityManager::persist);

        alert = feat(null, "Alert", false);
        Feature alwaysAlert = new Feature();
        alwaysAlert.setName("Always Alert");
        alert.adopt(alwaysAlert);
        alert.getFeatures().add(alwaysAlert);

        resilient = feat(null, "Resilient", false);
        resilientAbility = scoreIncrease(topChoice(resilient, "Ability", 1, SelectionType.ABILITY, 1), Ability.values());
        resilientAbility.setGrantsSavingThrow(true);

        skilled = feat(null, "Skilled", false);
        skilledPicks = topChoice(skilled, "Proficiencies", 1, SelectionType.PROFICIENCY, 3);
        skilledPicks.setProficiencyCategory(ProficiencyCategory.SKILL);
        skilledPicks.setSecondProficiencyCategory(ProficiencyCategory.TOOL);

        elementalAdept = feat(null, "Elemental Adept", true);
        Feature damageType = topChoice(elementalAdept, "Damage Type", 1, SelectionType.OPTIONS, 1);
        for (String type : List.of("Acid", "Cold", "Fire", "Lightning", "Thunder")) {
            option(damageType, type);
        }

        athlete = feat(null, "Athlete", false);
        athleteAbility = scoreIncrease(topChoice(athlete, "Ability", 1, SelectionType.ABILITY, 1),
                Ability.STR, Ability.DEX);

        CharacterClass bard = entityManager.persist(new CharacterClass(null, null, "Bard", new ArrayList<>()));
        CharacterClass wizard = entityManager.persist(new CharacterClass(null, null, "Wizard", new ArrayList<>()));
        viciousMockery = persistSpell("Vicious Mockery", 0, bard);
        light = persistSpell("Light", 0, bard, wizard);
        healingWord = persistSpell("Healing Word", 1, bard);
        fireBolt = persistSpell("Fire Bolt", 0, wizard);

        // Magic Initiate: a class option, under it two cantrips and one
        // 1st-level spell of that class and its spellcasting ability.
        magicInitiate = feat(null, "Magic Initiate", false);
        magicClass = topChoice(magicInitiate, "Class", 1, SelectionType.OPTIONS, 1);
        bardOption = option(magicClass, "Bard");
        bardCantrips = spells(nestedChoice(bardOption, "Cantrips", SelectionType.SPELLS, 2), 0, bard);
        bardSpells = spells(nestedChoice(bardOption, "Spell", SelectionType.SPELLS, 1), 1, bard);
        bardSpellcasting = spellcasting(nestedChoice(bardOption, "Spellcasting Ability", SelectionType.ABILITY, 1),
                Ability.CHA);
        wizardOption = option(magicClass, "Wizard");
        spells(nestedChoice(wizardOption, "Cantrips", SelectionType.SPELLS, 2), 0, wizard);
        spellcasting(nestedChoice(wizardOption, "Spellcasting Ability", SelectionType.ABILITY, 1), Ability.INT);

        feyTouched = feat(null, "Fey Touched", false);
        feyCasting = spellcasting(topChoice(feyTouched, "Spellcasting Ability", 1, SelectionType.ABILITY, 1),
                Ability.INT, Ability.WIS, Ability.CHA);

        adaptable = feat(null, "Adaptable", false);
        adaptableChoice = topChoice(adaptable, "Focus", 1, SelectionType.OPTIONS, 1);
        bodyOption = option(adaptableChoice, "Body");
        scoreIncrease(nestedChoice(bodyOption, "Ability", SelectionType.ABILITY, 1), Ability.STR, Ability.CON);
        mindOption = option(adaptableChoice, "Mind");
        mindAbility = scoreIncrease(nestedChoice(mindOption, "Ability", SelectionType.ABILITY, 1),
                Ability.INT, Ability.WIS);

        foreignHomebrew = feat(OTHER_CAMPAIGN, "Foreign", false);

        // Features, options, nested choices and pick counts follow by cascade.
        for (Feat feat : List.of(alert, resilient, skilled, elementalAdept, athlete, magicInitiate, feyTouched,
                adaptable, foreignHomebrew)) {
            entityManager.persist(feat);
        }
        entityManager.flush();
    }

    private SkillDefinition persistSkill(String name, Ability main, Set<CharacterSheetView> views) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(main);
        def.getViews().addAll(views);
        return entityManager.persist(def);
    }

    private static Feat feat(Long campaignId, String name, boolean repeatable) {
        Feat feat = new Feat(null, campaignId, name);
        feat.setRepeatable(repeatable);
        return feat;
    }

    private static Feature choice(String name, int level, SelectionType type, int picks) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(FeatureKind.CHOICE);
        feature.setSelectionType(type);
        feature.getPickCounts().add(new FeaturePickCount(null, feature, level, picks));
        return feature;
    }

    private static Feature topChoice(FeatureRoot root, String name, int level, SelectionType type, int picks) {
        Feature feature = choice(name, level, type, picks);
        root.adopt(feature);
        root.getFeatures().add(feature);
        return feature;
    }

    private static Feature option(Feature choice, String name) {
        Feature option = new Feature();
        option.setName(name);
        option.setLevel(choice.getLevel());
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(choice);
        choice.getOptions().add(option);
        return option;
    }

    private static Feature nestedChoice(Feature option, String name, SelectionType type, int picks) {
        Feature nested = choice(name, option.getLevel(), type, picks);
        nested.setParentFeature(option);
        option.getOptions().add(nested);
        return nested;
    }

    private static Feature scoreIncrease(Feature choice, Ability... allowed) {
        choice.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        choice.getSelectionAbilities().addAll(List.of(allowed));
        return choice;
    }

    private static Feature spellcasting(Feature choice, Ability... allowed) {
        choice.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        choice.getSelectionAbilities().addAll(List.of(allowed));
        return choice;
    }

    // classes: the seeded class lists the spell is on.
    private Spell persistSpell(String name, int level, CharacterClass... classes) {
        Spell spell = new Spell();
        spell.setName(name);
        spell.setLevel(level);
        spell.getCastingClasses().addAll(List.of(classes));
        return entityManager.persist(spell);
    }

    private static Feature spells(Feature choice, int spellLevel, CharacterClass spellClass) {
        choice.setSpellLevel(spellLevel);
        choice.setSpellClass(spellClass);
        return choice;
    }

    private static PickDraftDTO spellPicks(Feature choice, Spell... spells) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setSpellIds(java.util.Arrays.stream(spells).map(Spell::getId).toList());
        return pick;
    }

    // A Fighter of the given level who is a Variant Human.
    private List<Source> sources(int level) {
        return List.of(new Source(Owner.CLASS, fighter.getName(), fighter.getFeatures(), level, true),
                new Source(Owner.SPECIES, variantHuman.getName(), variantHuman.getFeatures(), level, false));
    }

    // The character's own picks with the ASI's "Feat" option picked.
    private PickIndex featOptionPicked() {
        return PickIndex.ofDraft(List.of(options(abilityScoreImprovement, asiFeatOption.getId())));
    }

    private Character storedCharacter(boolean imported) {
        Character character = new Character();
        character.setCampaignId(CAMPAIGN);
        character.setImported(imported);
        return entityManager.persist(character);
    }

    private CharacterFeat storedRow(Character character, String name, Feat feat) {
        CharacterFeat row = new CharacterFeat(null, character, name, feat, character.getFeats().size());
        character.getFeats().add(row);
        entityManager.persist(row);
        entityManager.flush();
        return row;
    }

    private static FeatDraftDTO entry(Long rowId, Feat feat, Feature choice, PickDraftDTO... picks) {
        FeatDraftDTO entry = new FeatDraftDTO();
        entry.setId(rowId);
        entry.setFeatId(feat == null ? null : feat.getId());
        entry.setChoiceFeatureId(choice == null ? null : choice.getId());
        entry.setPicks(new ArrayList<>(List.of(picks)));
        return entry;
    }

    private static PickDraftDTO options(Feature choice, Long... optionIds) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setOptionIds(List.of(optionIds));
        return pick;
    }

    private static PickDraftDTO abilities(Feature choice, String... names) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setAbilities(List.of(names));
        return pick;
    }

    private static PickDraftDTO proficiencies(Feature choice, List<Long> skillIds, List<String> values) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setSkillIds(skillIds);
        pick.setValues(values);
        return pick;
    }

    // A native character being created: Fighter 4, "Feat" picked on the ASI.
    private List<DraftFieldErrorDTO> validate(FeatDraftDTO... feats) {
        return validator.validate(CAMPAIGN, List.of(feats), null, sources(4), featOptionPicked());
    }

    private List<DraftFieldErrorDTO> validateStored(Character stored, FeatDraftDTO... feats) {
        return validator.validate(CAMPAIGN, List.of(feats), stored, sources(4), featOptionPicked());
    }

    private static void assertSingle(List<DraftFieldErrorDTO> errors, String field, String message) {
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).getTab()).isEqualTo("FEATS");
        assertThat(errors.get(0).getField()).isEqualTo(field);
        assertThat(errors.get(0).getMessage()).isEqualTo(message);
    }

    private static String pickField(Feature selection) {
        return "feats[0].picks[" + selection.getId() + "]";
    }

    // ---- the entry ----

    @Test
    void validFeatOnAnAsi() {
        assertThat(validate(entry(null, alert, asiFeat))).isEmpty();
    }

    @Test
    void validFeatOnVariantHuman() {
        assertThat(validate(entry(null, resilient, vhFeat, abilities(resilientAbility, "CON")))).isEmpty();
    }

    @Test
    void unknownFeat() {
        FeatDraftDTO entry = entry(null, null, vhFeat);
        entry.setFeatId(999_999L);
        assertSingle(validate(entry), "feats[0]", "Unknown feat.");
    }

    @Test
    void otherCampaignsFeat() {
        assertSingle(validate(entry(null, foreignHomebrew, vhFeat)), "feats[0]", "Unknown feat.");
    }

    @Test
    void foreignRowId() {
        Character stored = storedCharacter(true);
        CharacterFeat foreign = storedRow(storedCharacter(true), "Alert", alert);
        assertSingle(validateStored(stored, entry(foreign.getId(), alert, null)), "feats[0]", "Unknown feat.");
    }

    @Test
    void rowIdOnCreate() {
        CharacterFeat row = storedRow(storedCharacter(true), "Alert", alert);
        assertSingle(validate(entry(row.getId(), alert, vhFeat)), "feats[0]", "Unknown feat.");
    }

    @Test
    void choiceNotOpen() {
        assertSingle(validator.validate(CAMPAIGN, List.of(entry(null, alert, asiFeat)), null, sources(3),
                featOptionPicked()), "feats[0]", "This choice isn't available.");
    }

    @Test
    void featOptionNotPicked() {
        assertSingle(validator.validate(CAMPAIGN, List.of(entry(null, alert, asiFeat)), null, sources(4),
                PickIndex.EMPTY), "feats[0]", "This choice isn't available.");
    }

    @Test
    void notAFeatChoice() {
        assertSingle(validate(entry(null, alert, fightingStyle)), "feats[0]", "This choice isn't available.");
    }

    @Test
    void twoFeatsOnOneChoice() {
        assertSingle(validate(entry(null, alert, vhFeat), entry(null, athlete, vhFeat)),
                "feats[1]", "This choice already has a feat.");
    }

    @Test
    void nonRepeatableTwice() {
        assertSingle(validate(entry(null, alert, asiFeat), entry(null, alert, vhFeat)),
                "feats[1]", "This feat can only be taken once.");
    }

    @Test
    void repeatableTwice() {
        assertThat(validate(entry(null, elementalAdept, asiFeat), entry(null, elementalAdept, vhFeat))).isEmpty();
    }

    @Test
    void nativeUnattached() {
        assertSingle(validate(entry(null, alert, null)), "feats[0]", "Attach this feat to a choice.");
        Character stored = storedCharacter(false);
        CharacterFeat row = storedRow(stored, "Alert", alert);
        assertSingle(validateStored(stored, entry(row.getId(), alert, null)),
                "feats[0]", "Attach this feat to a choice.");
    }

    @Test
    void importedUnattached() {
        Character stored = storedCharacter(true);
        CharacterFeat row = storedRow(stored, "Alert", alert);
        assertThat(validateStored(stored, entry(row.getId(), alert, null))).isEmpty();
    }

    // P10
    @Test
    void keptUnlinkedPdfRow() {
        Character stored = storedCharacter(true);
        CharacterFeat row = storedRow(stored, "Homebrew Thing", null);
        assertThat(validateStored(stored, entry(row.getId(), null, null))).isEmpty();
    }

    // Controller ruling: "only once" applies to a feat new in this save.
    @Test
    void duplicatePdfFeatsAreKept() {
        Character stored = storedCharacter(true);
        CharacterFeat first = storedRow(stored, "Alert", alert);
        CharacterFeat second = storedRow(stored, "Alert", alert);
        assertThat(validateStored(stored, entry(first.getId(), alert, null), entry(second.getId(), alert, null)))
                .isEmpty();
        // A new Alert next to the kept ones is still rejected, before or after them.
        assertSingle(validateStored(stored, entry(first.getId(), alert, null), entry(null, alert, vhFeat)),
                "feats[1]", "This feat can only be taken once.");
        assertSingle(validateStored(stored, entry(null, alert, vhFeat), entry(first.getId(), alert, null)),
                "feats[0]", "This feat can only be taken once.");
        // So is a kept row that switches to Alert.
        CharacterFeat athleteRow = storedRow(stored, "Athlete", athlete);
        assertSingle(validateStored(stored, entry(first.getId(), alert, null), entry(athleteRow.getId(), alert, null)),
                "feats[1]", "This feat can only be taken once.");
    }

    // P10, controller ruling: an unlinked PDF row can only be kept or removed.
    @Test
    void unlinkedPdfRowCannotGetAFeat() {
        Character stored = storedCharacter(true);
        CharacterFeat row = storedRow(stored, "Homebrew Thing", null);
        assertSingle(validateStored(stored, entry(row.getId(), alert, null)), "feats[0]", "Unknown feat.");
    }

    @Test
    void unlinkedWithoutRow() {
        assertSingle(validate(entry(null, null, null)), "feats[0]", "Unknown feat.");
    }

    // P10: only a row without a catalogue feat may come without featId.
    @Test
    void noFeatIdOnALinkedRow() {
        Character stored = storedCharacter(true);
        CharacterFeat row = storedRow(stored, "Alert", alert);
        assertSingle(validateStored(stored, entry(row.getId(), null, null)), "feats[0]", "Unknown feat.");
    }

    @Test
    void oneErrorPerEntry() {
        FeatDraftDTO entry = entry(null, null, fightingStyle, abilities(resilientAbility, "CON", "STR"));
        entry.setFeatId(999_999L);
        assertSingle(validate(entry), "feats[0]", "Unknown feat.");
    }

    @Test
    void errorsFollowTheOrderOfTheEntries() {
        List<DraftFieldErrorDTO> errors = validate(entry(null, alert, null),
                entry(null, resilient, vhFeat, abilities(resilientAbility, "CON", "STR")),
                entry(null, foreignHomebrew, asiFeat));
        assertThat(errors).extracting(DraftFieldErrorDTO::getTab).containsOnly("FEATS");
        assertThat(errors).extracting(DraftFieldErrorDTO::getField).containsExactly(
                "feats[0]", "feats[1].picks[" + resilientAbility.getId() + "]", "feats[2]");
    }

    // ---- the entry's own picks ----

    @Test
    void featPickTooMany() {
        assertSingle(validate(entry(null, resilient, vhFeat, abilities(resilientAbility, "CON", "STR"))),
                pickField(resilientAbility), "Pick at most 1.");
    }

    @Test
    void featPickNotAllowed() {
        assertSingle(validate(entry(null, athlete, vhFeat, abilities(athleteAbility, "CON"))),
                pickField(athleteAbility), "Not an allowed pick.");
    }

    @Test
    void skilledSkillsAndTools() {
        assertThat(validate(entry(null, skilled, vhFeat, proficiencies(skilledPicks,
                List.of(athletics.getId(), stealth.getId()), List.of("LUTE"))))).isEmpty();
    }

    @Test
    void skilledUnknownValue() {
        assertSingle(validate(entry(null, skilled, vhFeat, proficiencies(skilledPicks, List.of(), List.of("BANJO")))),
                pickField(skilledPicks), "Unknown proficiency.");
        // A constant of a category the choice doesn't name.
        assertSingle(validate(entry(null, skilled, vhFeat, proficiencies(skilledPicks, List.of(), List.of("ELVISH")))),
                pickField(skilledPicks), "Unknown proficiency.");
        // P2: only the standard skills can be picked.
        assertSingle(validate(entry(null, skilled, vhFeat,
                        proficiencies(skilledPicks, List.of(customSkill.getId()), List.of()))),
                pickField(skilledPicks), "Unknown proficiency.");
        assertSingle(validate(entry(null, skilled, vhFeat, abilities(skilledPicks, "STR"))),
                pickField(skilledPicks), "Unknown proficiency.");
    }

    @Test
    void skilledFourPicks() {
        assertSingle(validate(entry(null, skilled, vhFeat, proficiencies(skilledPicks,
                        List.of(athletics.getId(), stealth.getId()), List.of("LUTE", "FLUTE")))),
                pickField(skilledPicks), "Pick at most 3.");
    }

    @Test
    void twoCategoryChoiceRejectsADuplicate() {
        assertSingle(validate(entry(null, skilled, vhFeat, proficiencies(skilledPicks,
                        List.of(athletics.getId(), athletics.getId()), List.of("LUTE")))),
                pickField(skilledPicks), "This is already picked.");
        assertSingle(validate(entry(null, skilled, vhFeat, proficiencies(skilledPicks,
                        List.of(athletics.getId()), List.of("LUTE", "LUTE")))),
                pickField(skilledPicks), "This is already picked.");
    }

    // ---- B3a (P6): spell picks and the picked spellcasting ability ----

    @Test
    void featSpellPicksAreValid() {
        assertThat(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()),
                spellPicks(bardCantrips, viciousMockery, light), spellPicks(bardSpells, healingWord)))).isEmpty();
    }

    @Test
    void featSpellOfAnotherClass() {
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()),
                        spellPicks(bardCantrips, viciousMockery, fireBolt))),
                pickField(bardCantrips), "Not an allowed pick.");
    }

    @Test
    void featSpellUnderAnUnpickedOption() {
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, wizardOption.getId()),
                        spellPicks(bardCantrips, viciousMockery))),
                pickField(bardCantrips), "This choice isn't available.");
        assertSingle(validate(entry(null, magicInitiate, vhFeat, spellPicks(bardCantrips, viciousMockery))),
                pickField(bardCantrips), "This choice isn't available.");
    }

    // B2b answered "This choice isn't available." for any pick on a spell choice.
    @Test
    void spellChoicePick() {
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()),
                        options(bardSpells, 1L))),
                pickField(bardSpells), "Unknown spell.");
        PickDraftDTO unknown = new PickDraftDTO();
        unknown.setFeatureId(bardSpells.getId());
        unknown.setSpellIds(List.of(999_999L));
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()), unknown)),
                pickField(bardSpells), "Unknown spell.");
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()),
                        spellPicks(bardCantrips, light, light))),
                pickField(bardCantrips), "This is already picked.");
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()),
                        spellPicks(bardSpells, healingWord, healingWord))),
                pickField(bardSpells), "Pick at most 1.");
    }

    @Test
    void multiAbilitySpellcastingPick() {
        assertThat(validate(entry(null, feyTouched, vhFeat, abilities(feyCasting, "WIS")))).isEmpty();
        assertSingle(validate(entry(null, feyTouched, vhFeat, abilities(feyCasting, "STR"))),
                pickField(feyCasting), "Not an allowed pick.");
        assertSingle(validate(entry(null, feyTouched, vhFeat, abilities(feyCasting, "INT", "WIS"))),
                pickField(feyCasting), "Pick at most 1.");
    }

    // P7/P6: the one-ability pick stays the server's.
    @Test
    void oneAbilitySpellcastingPickIsStillUnavailable() {
        assertSingle(validate(entry(null, magicInitiate, vhFeat, options(magicClass, bardOption.getId()),
                        abilities(bardSpellcasting, "CHA"))),
                pickField(bardSpellcasting), "This choice isn't available.");
    }

    @Test
    void nestedPickWithoutItsOption() {
        assertSingle(validate(entry(null, adaptable, vhFeat, options(adaptableChoice, bodyOption.getId()),
                        abilities(mindAbility, "INT"))),
                pickField(mindAbility), "This choice isn't available.");
        assertThat(validate(entry(null, adaptable, vhFeat, options(adaptableChoice, mindOption.getId()),
                abilities(mindAbility, "INT")))).isEmpty();
    }

    // Only the first `picks needed` options open their nested choices.
    @Test
    void nestedPickUnderASurplusOption() {
        List<DraftFieldErrorDTO> errors = validate(entry(null, adaptable, vhFeat,
                options(adaptableChoice, bodyOption.getId(), mindOption.getId()), abilities(mindAbility, "INT")));
        assertThat(errors).extracting(DraftFieldErrorDTO::getField)
                .containsExactly(pickField(adaptableChoice), pickField(mindAbility));
        assertThat(errors).extracting(DraftFieldErrorDTO::getMessage)
                .containsExactly("Pick at most 1.", "This choice isn't available.");
    }

    @Test
    void pickOnAnotherFeatsChoice() {
        assertSingle(validate(entry(null, alert, vhFeat, abilities(resilientAbility, "CON"))),
                pickField(resilientAbility), "This choice isn't available.");
    }

    // B2b final review: an Expertise choice that requires proficiency accepts
    // a skill the character is proficient in.
    @Test
    void featExpertiseChoiceAcceptsAProficientSkill() {
        Feat skillExpert = feat(null, "Skill Expert", false);
        Feature expertise = topChoice(skillExpert, "Expertise", 1, SelectionType.PROFICIENCY, 1);
        expertise.setProficiencyCategory(ProficiencyCategory.SKILL);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);
        entityManager.persist(skillExpert);
        entityManager.flush();
        List<FeatDraftDTO> feats = List.of(entry(null, skillExpert, vhFeat,
                proficiencies(expertise, List.of(stealth.getId()), List.of())));

        assertSingle(validator.validate(CAMPAIGN, feats, null, sources(4), featOptionPicked(), Set.of()),
                pickField(expertise), "You need proficiency in this skill first.");
        assertThat(validator.validate(CAMPAIGN, feats, null, sources(4), featOptionPicked(), Set.of(stealth.getId())))
                .isEmpty();
    }

    @Test
    void tooFewFeatPicksIsFine() {
        assertThat(validate(entry(null, resilient, vhFeat))).isEmpty();
        // P7 of B1: an entry without any pick is ignored.
        PickDraftDTO empty = new PickDraftDTO();
        empty.setFeatureId(999_999L);
        assertThat(validate(entry(null, resilient, vhFeat, empty))).isEmpty();
    }
}

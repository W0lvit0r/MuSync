package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Owner;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Source;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterPickValidator.class, SpellChoiceRules.class, ClassSpellLists.class})
class CharacterPickValidatorTest {

    private static final Long CAMPAIGN = 1L;
    private static final Long OTHER_CAMPAIGN = 2L;

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterPickValidator validator;

    private SkillDefinition athletics;
    private SkillDefinition history;
    private SkillDefinition insight;
    private SkillDefinition stealth;
    private SkillDefinition arcana;
    private SkillDefinition perception;
    private SkillDefinition customSkill;

    private CharacterClass fighter;
    private Feature fightingStyle;
    private Feature archery;
    private Feature defense;
    private Feature archeryFocus;
    private Feature longbow;
    private Feature maneuvers;
    private Feature parry;
    private Feature fighterSkills;
    private Feature abilityScoreImprovement;
    private Feature asiScoresOption;
    private Feature asiFeatOption;
    private Feature asiFeatChoice;
    private Feature asiAbilities;
    private Feature laterChoice;
    private Feature tripleChoice;
    private Feature variantHumanChoice;
    private Feature halfElfChoice;

    private CharacterClass rogue;
    private Feature rogueSkills;
    private Feature expertise;
    private Feature multiclassSkill;

    private CharacterClass bard;
    private Feature bardSkills;
    private Feature bardExpertise;

    private Subclass knowledgeDomain;
    private Feature blessings;

    private Species dwarf;
    private Feature toolChoice;
    private Feature languageChoice;
    private Species elf;
    private Feature elfChoice;

    // B3a: spell choices.
    private Feature speciesCantrip;
    private Feature speciesCasting;
    private CharacterClass warlock;
    private Feature pactBoon;
    private Feature bladeOption;
    private Feature tomeOption;
    private Feature tomeCantrips;
    private Feature mysticArcanum;
    private Feature ritualSpells;
    private Feature attackCantrip;
    private Spell fireBolt;
    private Spell guidance;
    private Spell eldritchBlast;
    private Spell light;
    private Spell eyebite;
    private Spell detectMagic;
    private Spell magicMissile;
    private Spell foreignHomebrew;

    @BeforeEach
    void seed() {
        athletics = persistSkill("Athletics", Ability.STR, Set.of(CharacterSheetView.COMBAT));
        history = persistSkill("History", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.SOCIAL));
        stealth = persistSkill("Stealth", Ability.DEX, Set.of(CharacterSheetView.EXPLORATION));
        arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        perception = persistSkill("Perception", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        customSkill = persistSkill("Basket Weaving", Ability.DEX, Set.of());

        fighter = persistClass("Fighter");
        fightingStyle = optionsChoice(fighter, "Fighting Style", 1, Map.of(1, 1));
        archery = option(fightingStyle, "Archery");
        defense = option(fightingStyle, "Defense");
        // B12: a choice nested under an option.
        archeryFocus = nestedChoice(archery, "Archery Focus", SelectionType.OPTIONS, Map.of(1, 1));
        longbow = option(archeryFocus, "Longbow");
        option(archeryFocus, "Shortbow");
        maneuvers = optionsChoice(fighter, "Maneuvers", 3, Map.of(3, 2));
        parry = option(maneuvers, "Parry");
        option(maneuvers, "Riposte");
        fighterSkills = skillChoice(fighter, "Skills", ClassScope.FIRST_CLASS, Map.of(1, 2), athletics, history, insight);
        // B2a: the real Ability Score Improvement shape.
        abilityScoreImprovement = optionsChoice(fighter, "Ability Score Improvement", 4, Map.of(4, 1));
        asiScoresOption = option(abilityScoreImprovement, "Ability Score Increase");
        asiAbilities = scoreIncrease(nestedChoice(asiScoresOption, "Scores", SelectionType.ABILITY, Map.of(4, 2)),
                true, Ability.values());
        asiFeatOption = option(abilityScoreImprovement, "Feat");
        asiFeatChoice = nestedChoice(asiFeatOption, "Feat", SelectionType.FEAT, Map.of(4, 1));
        // P4: every option nests a choice nobody picks (B3a: spell choices are
        // picked now, so both options nest a one-ability spellcasting choice).
        laterChoice = optionsChoice(fighter, "Later", 4, Map.of(4, 1));
        spellcasting(nestedChoice(option(laterChoice, "Bard"), "Casting", SelectionType.ABILITY, Map.of(4, 1)),
                Ability.CHA);
        spellcasting(nestedChoice(option(laterChoice, "Wizard"), "Casting", SelectionType.ABILITY, Map.of(4, 1)),
                Ability.INT);
        tripleChoice = scoreIncrease(abilityChoice(fighter, "Triple", 4, Map.of(4, 3)), true, Ability.values());
        persistTree(fighter);

        rogue = persistClass("Rogue");
        rogueSkills = skillChoice(rogue, "Skills", ClassScope.FIRST_CLASS, Map.of(1, 4),
                stealth, perception, athletics, insight);
        expertise = skillChoice(rogue, "Expertise", null, Map.of(1, 2, 6, 4));
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);
        multiclassSkill = skillChoice(rogue, "multiclass-skill", ClassScope.MULTICLASS, Map.of(1, 1));
        persistTree(rogue);

        bard = persistClass("Bard");
        bardSkills = skillChoice(bard, "Skills", ClassScope.FIRST_CLASS, Map.of(1, 3));
        bardExpertise = skillChoice(bard, "Expertise", null, Map.of(1, 2));
        bardExpertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        bardExpertise.setRequiresProficiency(true);
        persistTree(bard);

        CharacterClass cleric = persistClass("Cleric");
        CharacterClass wizard = persistClass("Wizard");
        CharacterClass sorcerer = persistClass("Sorcerer");
        CharacterClass druid = persistClass("Druid");
        warlock = persistClass("Warlock");
        fireBolt = persistSpell(null, "Fire Bolt", 0, wizard, sorcerer);
        fireBolt.setAttackRoll(true);
        guidance = persistSpell(null, "Guidance", 0, cleric, druid);
        eldritchBlast = persistSpell(null, "Eldritch Blast", 0, warlock);
        eldritchBlast.setAttackRoll(true);
        light = persistSpell(null, "Light", 0, cleric, wizard);
        eyebite = persistSpell(null, "Eyebite", 6, warlock);
        detectMagic = persistSpell(null, "Detect Magic", 1, wizard);
        detectMagic.setRitual(true);
        magicMissile = persistSpell(null, "Magic Missile", 1, wizard);
        foreignHomebrew = persistSpell(OTHER_CAMPAIGN, "Their Cantrip", 0);

        // Pact of the Tome nests three cantrips of any class under its option;
        // a Mystic Arcanum at 11; a ritual-only and an attack-roll-only choice.
        pactBoon = optionsChoice(warlock, "Pact Boon", 3, Map.of(3, 1));
        bladeOption = option(pactBoon, "Pact of the Blade");
        tomeOption = option(pactBoon, "Pact of the Tome");
        tomeCantrips = spells(nestedChoice(tomeOption, "Cantrips", SelectionType.SPELLS, Map.of(3, 3)), 0, null);
        mysticArcanum = spellChoice(warlock, "Mystic Arcanum (6th)", 11, 1, 6, warlock);
        ritualSpells = spellChoice(warlock, "Ritual Spells", 1, 2, 1, null);
        ritualSpells.setRitualOnly(true);
        attackCantrip = spellChoice(warlock, "Attack Cantrip", 1, 1, 0, null);
        attackCantrip.setAttackRollOnly(true);
        persistTree(warlock);
        knowledgeDomain = entityManager.persist(new Subclass(null, cleric, null, "Knowledge Domain"));
        blessings = skillChoice(knowledgeDomain, "Blessings of Knowledge", null, Map.of(1, 2), arcana, history);
        blessings.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        persistTree(knowledgeDomain);

        dwarf = entityManager.persist(new Species(null, null, null, "Dwarf"));
        toolChoice = valueChoice(dwarf, "Tool Proficiency", ProficiencyCategory.TOOL, "SMITHS_TOOLS", "MASONS_TOOLS");
        languageChoice = valueChoice(dwarf, "Extra Language", ProficiencyCategory.LANGUAGE);
        grantedSkill(dwarf, "Keen Senses", perception);
        // Variant-Human-shaped (any two, no repeat) and Half-Elf-shaped (two of five).
        variantHumanChoice = scoreIncrease(abilityChoice(dwarf, "Variant Scores", 1, Map.of(1, 2)), false, Ability.values());
        halfElfChoice = scoreIncrease(abilityChoice(dwarf, "Half-Elf Scores", 1, Map.of(1, 2)), false,
                Ability.STR, Ability.DEX, Ability.CON, Ability.INT, Ability.WIS);
        // High-Elf-shaped: one Wizard cantrip, cast with one of three abilities.
        speciesCantrip = spellChoice(dwarf, "Cantrip", 1, 1, 0, wizard);
        speciesCasting = spellcasting(abilityChoice(dwarf, "Spellcasting Ability", 1, Map.of(1, 1)),
                Ability.INT, Ability.WIS, Ability.CHA);
        persistTree(dwarf);

        elf = entityManager.persist(new Species(null, null, null, "Elf"));
        elfChoice = valueChoice(elf, "Extra Language", ProficiencyCategory.LANGUAGE);
        persistTree(elf);
        entityManager.flush();
    }

    private SkillDefinition persistSkill(String name, Ability main, Set<CharacterSheetView> views) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(main);
        def.getViews().addAll(views);
        return entityManager.persist(def);
    }

    private CharacterClass persistClass(String name) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        cls.setHitDie(Die.D10);
        return entityManager.persist(cls);
    }

    private static Feature choice(String name, int level, SelectionType type, Map<Integer, Integer> pickCounts) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(FeatureKind.CHOICE);
        feature.setSelectionType(type);
        pickCounts.forEach((atLevel, picks) ->
                feature.getPickCounts().add(new FeaturePickCount(null, feature, atLevel, picks)));
        return feature;
    }

    private static Feature optionsChoice(FeatureRoot root, String name, int level, Map<Integer, Integer> pickCounts) {
        Feature feature = choice(name, level, SelectionType.OPTIONS, pickCounts);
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

    private static Feature nestedChoice(Feature option, String name, SelectionType type, Map<Integer, Integer> pickCounts) {
        Feature nested = choice(name, option.getLevel(), type, pickCounts);
        nested.setParentFeature(option);
        option.getOptions().add(nested);
        return nested;
    }

    private static Feature abilityChoice(FeatureRoot root, String name, int level, Map<Integer, Integer> pickCounts) {
        Feature feature = choice(name, level, SelectionType.ABILITY, pickCounts);
        root.adopt(feature);
        root.getFeatures().add(feature);
        return feature;
    }

    private static Feature scoreIncrease(Feature choice, boolean allowRepeat, Ability... allowed) {
        choice.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        choice.setAllowRepeat(allowRepeat);
        choice.getSelectionAbilities().addAll(List.of(allowed));
        return choice;
    }

    private static Feature spellcasting(Feature choice, Ability... allowed) {
        choice.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        choice.getSelectionAbilities().addAll(List.of(allowed));
        return choice;
    }

    // classes: the seeded class lists the spell is on.
    private Spell persistSpell(Long campaignId, String name, int level, CharacterClass... classes) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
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

    private static Feature spellChoice(FeatureRoot root, String name, int level, int picks, int spellLevel,
                                       CharacterClass spellClass) {
        Feature feature = spells(choice(name, level, SelectionType.SPELLS, Map.of(level, picks)), spellLevel, spellClass);
        root.adopt(feature);
        root.getFeatures().add(feature);
        return feature;
    }

    // An empty allowed list means any skill.
    private static Feature skillChoice(FeatureRoot root, String name, ClassScope scope, Map<Integer, Integer> pickCounts,
                                       SkillDefinition... allowed) {
        Feature feature = choice(name, 1, SelectionType.PROFICIENCY, pickCounts);
        feature.setProficiencyCategory(ProficiencyCategory.SKILL);
        feature.setClassScope(scope);
        for (SkillDefinition skill : allowed) {
            feature.getAllowedValues().add(FeatureSelectionValue.skill(feature, skill));
        }
        root.adopt(feature);
        root.getFeatures().add(feature);
        return feature;
    }

    private static Feature valueChoice(FeatureRoot root, String name, ProficiencyCategory category, String... allowed) {
        Feature feature = choice(name, 1, SelectionType.PROFICIENCY, Map.of(1, 1));
        feature.setProficiencyCategory(category);
        for (String value : allowed) {
            feature.getAllowedValues().add(FeatureSelectionValue.value(feature, value));
        }
        root.adopt(feature);
        root.getFeatures().add(feature);
        return feature;
    }

    private static void grantedSkill(FeatureRoot root, String name, SkillDefinition skill) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(1);
        Passive passive = new Passive(null, feature, name, null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        ProficiencyEffect effect = new ProficiencyEffect();
        effect.setPassive(passive);
        effect.setCategory(ProficiencyCategory.SKILL);
        effect.setSkillDefinition(skill);
        effect.setLevel(ProficencyLevel.FULL);
        passive.getProficiencyEffects().add(effect);
        feature.setPassives(new ArrayList<>(List.of(passive)));
        root.adopt(feature);
        root.getFeatures().add(feature);
    }

    // Options, pick counts, allowed values and passives follow by cascade.
    private void persistTree(FeatureRoot root) {
        root.getFeatures().forEach(entityManager::persist);
    }

    private static Source source(CharacterClass cls, int level, boolean firstClass) {
        return new Source(Owner.CLASS, cls.getName(), cls.getFeatures(), level, firstClass);
    }

    private Source dwarfSource(int totalLevel) {
        return new Source(Owner.SPECIES, dwarf.getName(), dwarf.getFeatures(), totalLevel, false);
    }

    // A single class at the given level, plus the dwarf.
    private List<Source> single(CharacterClass cls, int level) {
        return List.of(source(cls, level, true), dwarfSource(level));
    }

    private static PickDraftDTO options(Feature choice, Long... optionIds) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setOptionIds(List.of(optionIds));
        return pick;
    }

    private static PickDraftDTO values(Feature choice, String... values) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setValues(List.of(values));
        return pick;
    }

    private static PickDraftDTO skills(Feature choice, Long... skillIds) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setSkillIds(List.of(skillIds));
        return pick;
    }

    private static PickDraftDTO abilities(Feature choice, String... names) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setAbilities(List.of(names));
        return pick;
    }

    private static PickDraftDTO spellPicks(Feature choice, Spell... spells) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setSpellIds(java.util.Arrays.stream(spells).map(Spell::getId).toList());
        return pick;
    }

    private List<DraftFieldErrorDTO> validate(List<Source> sources, PickDraftDTO... picks) {
        return validate(sources, Set.of(), picks);
    }

    private List<DraftFieldErrorDTO> validate(List<Source> sources, Set<Long> baseline, PickDraftDTO... picks) {
        return validator.validate(CAMPAIGN, sources, dwarf.getFeatures(), List.of(picks), baseline);
    }

    private static void assertSingle(List<DraftFieldErrorDTO> errors, String tab, Long featureId, String message) {
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0).getTab()).isEqualTo(tab);
        assertThat(errors.get(0).getField()).isEqualTo("picks[" + featureId + "]");
        assertThat(errors.get(0).getMessage()).isEqualTo(message);
    }

    @Test
    void validPicks() {
        assertThat(validate(single(fighter, 1),
                options(fightingStyle, defense.getId()),
                skills(fighterSkills, athletics.getId(), history.getId()),
                values(toolChoice, "SMITHS_TOOLS"),
                values(languageChoice, "ELVISH"))).isEmpty();
    }

    // B5
    @Test
    void tooFewIsFine() {
        assertThat(validate(single(fighter, 1))).isEmpty();
    }

    // P7
    @Test
    void emptyEntriesAreIgnored() {
        PickDraftDTO empty = new PickDraftDTO();
        empty.setFeatureId(999_999L);
        assertThat(validate(single(fighter, 1), empty)).isEmpty();
    }

    @Test
    void unknownFeature() {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(999_999L);
        pick.setOptionIds(List.of(defense.getId()));
        assertSingle(validate(single(fighter, 1), pick), "CLASS", 999_999L, "This choice isn't available.");
    }

    @Test
    void notReached() {
        assertSingle(validate(single(fighter, 2), options(maneuvers, parry.getId())),
                "CLASS", maneuvers.getId(), "This choice isn't available.");
    }

    @Test
    void wrongScope() {
        List<Source> sources = List.of(source(rogue, 1, true), source(fighter, 1, false), dwarfSource(2));
        assertSingle(validate(sources, skills(fighterSkills, athletics.getId())),
                "CLASS", fighterSkills.getId(), "This choice isn't available.");
    }

    @Test
    void multiclassScopeOnSecondEntry() {
        List<Source> sources = List.of(source(fighter, 1, true), source(rogue, 1, false), dwarfSource(2));
        assertThat(validate(sources, skills(multiclassSkill, stealth.getId()))).isEmpty();
    }

    @Test
    void otherClassChoice() {
        assertSingle(validate(single(fighter, 1), skills(rogueSkills, stealth.getId())),
                "CLASS", rogueSkills.getId(), "This choice isn't available.");
    }

    // The tab is SPECIES only for a feature of the draft's own species.
    @Test
    void speciesChoiceOfAnotherSpecies() {
        assertSingle(validate(single(fighter, 1), values(elfChoice, "ELVISH")),
                "CLASS", elfChoice.getId(), "This choice isn't available.");
    }

    // P4
    @Test
    void deferredChoice() {
        Long firstOption = laterChoice.getOptions().get(0).getId();
        assertSingle(validate(single(fighter, 4), options(laterChoice, firstOption)),
                "CLASS", laterChoice.getId(), "This choice isn't available.");
    }

    // ---- B3a: spell picks ----

    @Test
    void validSpeciesCantrip() {
        assertThat(validate(single(fighter, 1), spellPicks(speciesCantrip, fireBolt))).isEmpty();
    }

    @Test
    void wrongClass() {
        assertSingle(validate(single(fighter, 1), spellPicks(speciesCantrip, guidance)),
                "SPECIES", speciesCantrip.getId(), "Not an allowed pick.");
    }

    @Test
    void wrongLevel() {
        assertSingle(validate(single(fighter, 1), spellPicks(speciesCantrip, eyebite)),
                "SPECIES", speciesCantrip.getId(), "Not an allowed pick.");
        // A Wizard spell of another level.
        assertSingle(validate(single(fighter, 1), spellPicks(speciesCantrip, magicMissile)),
                "SPECIES", speciesCantrip.getId(), "Not an allowed pick.");
    }

    @Test
    void unknownSpell() {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(speciesCantrip.getId());
        pick.setSpellIds(List.of(999_999L));
        assertSingle(validate(single(fighter, 1), pick), "SPECIES", speciesCantrip.getId(), "Unknown spell.");
    }

    @Test
    void otherCampaignsHomebrewSpell() {
        assertSingle(validate(single(fighter, 1), spellPicks(speciesCantrip, foreignHomebrew)),
                "SPECIES", speciesCantrip.getId(), "Unknown spell.");
        assertSingle(validate(single(warlock, 3), options(pactBoon, tomeOption.getId()),
                        spellPicks(tomeCantrips, foreignHomebrew)),
                "CLASS", tomeCantrips.getId(), "Unknown spell.");
    }

    @Test
    void otherKindOnSpellChoice() {
        assertSingle(validate(single(fighter, 1), values(speciesCantrip, "ELVISH")),
                "SPECIES", speciesCantrip.getId(), "Unknown spell.");
    }

    @Test
    void spellOnOptionsChoice() {
        assertSingle(validate(single(fighter, 1), spellPicks(fightingStyle, fireBolt)),
                "CLASS", fightingStyle.getId(), "Unknown option.");
    }

    @Test
    void spellOnOtherChoices() {
        assertSingle(validate(single(fighter, 1), spellPicks(fighterSkills, fireBolt)),
                "CLASS", fighterSkills.getId(), "Unknown proficiency.");
        assertSingle(validate(single(fighter, 1), spellPicks(toolChoice, fireBolt)),
                "SPECIES", toolChoice.getId(), "Unknown proficiency.");
        assertSingle(validate(single(fighter, 1), spellPicks(variantHumanChoice, fireBolt)),
                "SPECIES", variantHumanChoice.getId(), "Unknown ability.");
    }

    @Test
    void sameSpellTwice() {
        assertSingle(validate(single(warlock, 3), options(pactBoon, tomeOption.getId()),
                        spellPicks(tomeCantrips, fireBolt, fireBolt)),
                "CLASS", tomeCantrips.getId(), "This is already picked.");
    }

    @Test
    void tomeTakesAnyClass() {
        assertThat(validate(single(warlock, 3), options(pactBoon, tomeOption.getId()),
                spellPicks(tomeCantrips, fireBolt, guidance, eldritchBlast))).isEmpty();
    }

    @Test
    void tomeWithoutTheOption() {
        assertSingle(validate(single(warlock, 3), spellPicks(tomeCantrips, fireBolt, guidance)),
                "CLASS", tomeCantrips.getId(), "This choice isn't available.");
        assertSingle(validate(single(warlock, 3), options(pactBoon, bladeOption.getId()),
                        spellPicks(tomeCantrips, fireBolt)),
                "CLASS", tomeCantrips.getId(), "This choice isn't available.");
    }

    @Test
    void tooManySpells() {
        assertSingle(validate(single(warlock, 3), options(pactBoon, tomeOption.getId()),
                        spellPicks(tomeCantrips, fireBolt, guidance, eldritchBlast, light)),
                "CLASS", tomeCantrips.getId(), "Pick at most 3.");
    }

    @Test
    void arcanumNeedsItsLevel() {
        assertSingle(validate(single(warlock, 10), spellPicks(mysticArcanum, eyebite)),
                "CLASS", mysticArcanum.getId(), "This choice isn't available.");
        assertThat(validate(single(warlock, 11), spellPicks(mysticArcanum, eyebite))).isEmpty();
    }

    @Test
    void ritualOnlyRejectsANonRitual() {
        assertSingle(validate(single(warlock, 1), spellPicks(ritualSpells, detectMagic, magicMissile)),
                "CLASS", ritualSpells.getId(), "Not an allowed pick.");
        assertThat(validate(single(warlock, 1), spellPicks(ritualSpells, detectMagic))).isEmpty();
    }

    @Test
    void attackRollOnlyRejectsOthers() {
        assertSingle(validate(single(warlock, 1), spellPicks(attackCantrip, guidance)),
                "CLASS", attackCantrip.getId(), "Not an allowed pick.");
        assertThat(validate(single(warlock, 1), spellPicks(attackCantrip, eldritchBlast))).isEmpty();
    }

    // A spellcasting ability with several allowed abilities is the player's pick.
    @Test
    void multiAbilitySpellcastingPick() {
        assertThat(validate(single(fighter, 1), abilities(speciesCasting, "WIS"))).isEmpty();
        assertSingle(validate(single(fighter, 1), abilities(speciesCasting, "STR")),
                "SPECIES", speciesCasting.getId(), "Not an allowed pick.");
        assertSingle(validate(single(fighter, 1), abilities(speciesCasting, "INT", "WIS")),
                "SPECIES", speciesCasting.getId(), "Pick at most 1.");
    }

    // ---- B2a: ability picks ----

    @Test
    void asiPlusOnePlusOne() {
        assertThat(validate(single(fighter, 4), options(abilityScoreImprovement, asiScoresOption.getId()),
                abilities(asiAbilities, "STR", "CON"))).isEmpty();
    }

    @Test
    void asiPlusTwo() {
        assertThat(validate(single(fighter, 4), options(abilityScoreImprovement, asiScoresOption.getId()),
                abilities(asiAbilities, "STR", "STR"))).isEmpty();
    }

    @Test
    void asiThreeTimesTheSame() {
        assertSingle(validate(single(fighter, 4), abilities(tripleChoice, "STR", "STR", "STR")),
                "CLASS", tripleChoice.getId(), "This is already picked.");
    }

    @Test
    void asiTooMany() {
        assertSingle(validate(single(fighter, 4), options(abilityScoreImprovement, asiScoresOption.getId()),
                        abilities(asiAbilities, "STR", "CON", "DEX")),
                "CLASS", asiAbilities.getId(), "Pick at most 2.");
    }

    @Test
    void asiWithoutTheOption() {
        assertSingle(validate(single(fighter, 4), abilities(asiAbilities, "STR", "CON")),
                "CLASS", asiAbilities.getId(), "This choice isn't available.");
        assertSingle(validate(single(fighter, 4), options(abilityScoreImprovement, asiFeatOption.getId()),
                        abilities(asiAbilities, "STR")),
                "CLASS", asiAbilities.getId(), "This choice isn't available.");
    }

    @Test
    void asiBelowLevel() {
        List<DraftFieldErrorDTO> errors = validate(single(fighter, 3),
                options(abilityScoreImprovement, asiScoresOption.getId()), abilities(asiAbilities, "STR", "CON"));
        assertThat(errors).extracting(DraftFieldErrorDTO::getTab).containsOnly("CLASS");
        assertThat(errors).extracting(DraftFieldErrorDTO::getField)
                .containsExactly("picks[" + abilityScoreImprovement.getId() + "]", "picks[" + asiAbilities.getId() + "]");
        assertThat(errors).extracting(DraftFieldErrorDTO::getMessage).containsOnly("This choice isn't available.");
    }

    @Test
    void unknownAbility() {
        assertSingle(validate(single(fighter, 4), options(abilityScoreImprovement, asiScoresOption.getId()),
                        abilities(asiAbilities, "LUCK")),
                "CLASS", asiAbilities.getId(), "Unknown ability.");
    }

    @Test
    void otherKindOnAbilityChoice() {
        assertSingle(validate(single(fighter, 4), options(abilityScoreImprovement, asiScoresOption.getId()),
                        skills(asiAbilities, athletics.getId())),
                "CLASS", asiAbilities.getId(), "Unknown ability.");
    }

    @Test
    void abilityOnOptionsChoice() {
        assertSingle(validate(single(fighter, 1), abilities(fightingStyle, "STR")),
                "CLASS", fightingStyle.getId(), "Unknown option.");
    }

    @Test
    void abilityOnSkillChoice() {
        assertSingle(validate(single(fighter, 1), abilities(fighterSkills, "STR")),
                "CLASS", fighterSkills.getId(), "Unknown proficiency.");
    }

    @Test
    void abilityOnValueChoice() {
        assertSingle(validate(single(fighter, 1), abilities(toolChoice, "STR")),
                "SPECIES", toolChoice.getId(), "Unknown proficiency.");
    }

    @Test
    void notAllowedAbility() {
        assertSingle(validate(single(fighter, 1), abilities(halfElfChoice, "CHA")),
                "SPECIES", halfElfChoice.getId(), "Not an allowed pick.");
    }

    @Test
    void repeatWithoutAllowRepeat() {
        assertSingle(validate(single(fighter, 1), abilities(variantHumanChoice, "STR", "STR")),
                "SPECIES", variantHumanChoice.getId(), "This is already picked.");
    }

    @Test
    void speciesAbilityPicks() {
        assertThat(validate(single(fighter, 1), abilities(variantHumanChoice, "STR", "DEX"))).isEmpty();
    }

    @Test
    void featOptionCanBePicked() {
        assertThat(validate(single(fighter, 4), options(abilityScoreImprovement, asiFeatOption.getId()))).isEmpty();
    }

    // B2b P6: a feat goes in `feats`, never in `picks`.
    @Test
    void pickEntryOnAFeatChoice() {
        assertSingle(validate(single(fighter, 4), options(abilityScoreImprovement, asiFeatOption.getId()),
                        options(asiFeatChoice, defense.getId())),
                "CLASS", asiFeatChoice.getId(), "Unknown option.");
        assertSingle(validate(single(fighter, 4), options(abilityScoreImprovement, asiFeatOption.getId()),
                        values(asiFeatChoice, "LUTE", "FLUTE")),
                "CLASS", asiFeatChoice.getId(), "Unknown option.");
    }

    // B12
    @Test
    void nestedWithoutParent() {
        assertSingle(validate(single(fighter, 1),
                        options(fightingStyle, defense.getId()), options(archeryFocus, longbow.getId())),
                "CLASS", archeryFocus.getId(), "This choice isn't available.");
    }

    @Test
    void nestedWithParent() {
        assertThat(validate(single(fighter, 1),
                options(fightingStyle, archery.getId()), options(archeryFocus, longbow.getId()))).isEmpty();
    }

    @Test
    void tooMany() {
        assertSingle(validate(single(fighter, 1), options(fightingStyle, archery.getId(), defense.getId())),
                "CLASS", fightingStyle.getId(), "Pick at most 1.");
    }

    @Test
    void countFollowsLevel() {
        Set<Long> proficient = Set.of(athletics.getId(), history.getId(), insight.getId(), stealth.getId());
        assertSingle(validate(single(rogue, 5), proficient,
                        skills(expertise, athletics.getId(), history.getId(), insight.getId())),
                "CLASS", expertise.getId(), "Pick at most 2.");
        assertThat(validate(single(rogue, 6), proficient,
                skills(expertise, athletics.getId(), history.getId(), insight.getId(), stealth.getId()))).isEmpty();
    }

    @Test
    void foreignOption() {
        assertSingle(validate(single(fighter, 3), options(fightingStyle, parry.getId())),
                "CLASS", fightingStyle.getId(), "Unknown option.");
    }

    @Test
    void valueOnOptionsChoice() {
        assertSingle(validate(single(fighter, 1), values(fightingStyle, "LUTE")),
                "CLASS", fightingStyle.getId(), "Unknown option.");
    }

    @Test
    void duplicateOption() {
        assertSingle(validate(single(fighter, 3), options(maneuvers, parry.getId(), parry.getId())),
                "CLASS", maneuvers.getId(), "This option is already picked.");
    }

    @Test
    void unknownConstant() {
        assertSingle(validate(single(fighter, 1), values(toolChoice, "BANJO")),
                "SPECIES", toolChoice.getId(), "Unknown proficiency.");
    }

    @Test
    void unknownSkill() {
        assertSingle(validate(single(fighter, 1), skills(fighterSkills, 999_999L)),
                "CLASS", fighterSkills.getId(), "Unknown proficiency.");
    }

    // P2: only the standard skills (those with a sheet view) can be picked.
    @Test
    void customSkillIsUnknown() {
        assertSingle(validate(single(bard, 1), skills(bardSkills, customSkill.getId())),
                "CLASS", bardSkills.getId(), "Unknown proficiency.");
    }

    @Test
    void skillOnToolChoice() {
        assertSingle(validate(single(fighter, 1), skills(toolChoice, athletics.getId())),
                "SPECIES", toolChoice.getId(), "Unknown proficiency.");
    }

    @Test
    void notAllowed() {
        assertSingle(validate(single(fighter, 1), skills(fighterSkills, stealth.getId())),
                "CLASS", fighterSkills.getId(), "Not an allowed pick.");
    }

    @Test
    void notAllowedValue() {
        assertSingle(validate(single(fighter, 1), values(toolChoice, "LUTE")),
                "SPECIES", toolChoice.getId(), "Not an allowed pick.");
    }

    @Test
    void duplicateSkill() {
        assertSingle(validate(single(fighter, 1), skills(fighterSkills, athletics.getId(), athletics.getId())),
                "CLASS", fighterSkills.getId(), "This is already picked.");
    }

    // B10
    @Test
    void expertiseNeedsProficiency() {
        assertSingle(validate(single(rogue, 1), skills(expertise, arcana.getId())),
                "CLASS", expertise.getId(), "You need proficiency in this skill first.");
    }

    @Test
    void expertiseFromSameDraftPick() {
        assertThat(validate(single(rogue, 1),
                skills(rogueSkills, stealth.getId()), skills(expertise, stealth.getId()))).isEmpty();
    }

    // P3
    @Test
    void expertiseFromBaseline() {
        assertThat(validate(single(rogue, 1), Set.of(arcana.getId()), skills(expertise, arcana.getId()))).isEmpty();
    }

    @Test
    void expertiseFromAFeatureGrant() {
        assertThat(validate(single(rogue, 1), skills(expertise, perception.getId()))).isEmpty();
    }

    @Test
    void expertiseWithoutRequirement() {
        List<Source> sources = List.of(
                new Source(Owner.CLASS, knowledgeDomain.getName(), knowledgeDomain.getFeatures(), 1, true),
                dwarfSource(1));
        assertThat(validate(sources, skills(blessings, arcana.getId()))).isEmpty();
    }

    // B10: a requiring Expertise pick is no proficiency for another one.
    @Test
    void expertiseChoicesDoNotJustifyEachOther() {
        List<Source> sources = List.of(source(rogue, 1, true), source(bard, 1, false), dwarfSource(2));
        List<DraftFieldErrorDTO> errors = validate(sources,
                skills(expertise, arcana.getId()), skills(bardExpertise, arcana.getId()));
        assertThat(errors).extracting(DraftFieldErrorDTO::getTab).containsExactly("CLASS", "CLASS");
        assertThat(errors).extracting(DraftFieldErrorDTO::getField)
                .containsExactly("picks[" + expertise.getId() + "]", "picks[" + bardExpertise.getId() + "]");
        assertThat(errors).extracting(DraftFieldErrorDTO::getMessage)
                .containsOnly("You need proficiency in this skill first.");
    }

    // An Expertise choice without the requirement grants the proficiency itself.
    @Test
    void expertiseFromANonRequiringExpertisePick() {
        List<Source> sources = List.of(source(rogue, 1, true),
                new Source(Owner.CLASS, knowledgeDomain.getName(), knowledgeDomain.getFeatures(), 1, false),
                dwarfSource(2));
        assertThat(validate(sources,
                skills(blessings, arcana.getId()), skills(expertise, arcana.getId()))).isEmpty();
    }

    // P8: the count rule comes before the foreign option.
    @Test
    void oneErrorPerChoice() {
        assertSingle(validate(single(fighter, 3), options(fightingStyle, archery.getId(), parry.getId())),
                "CLASS", fightingStyle.getId(), "Pick at most 1.");
    }

    @Test
    void errorsFollowTheOrderOfThePicks() {
        List<DraftFieldErrorDTO> errors = validate(single(fighter, 1),
                values(toolChoice, "BANJO"), skills(fighterSkills, stealth.getId()));
        assertThat(errors).extracting(DraftFieldErrorDTO::getField)
                .containsExactly("picks[" + toolChoice.getId() + "]", "picks[" + fighterSkills.getId() + "]");
    }
}

package org.wolvitor.CharacterSheet.startup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.Classes.startup.SrdClassFeatureSeedApplier;
import org.wolvitor.Classes.startup.SrdFeatSeedApplier;
import org.wolvitor.Classes.startup.SrdSpeciesSeedApplier;
import org.wolvitor.Classes.startup.SrdSubclassSeedApplier;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.entry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.flat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualSkillMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualValueMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onValue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.passive;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.speedEntry;

// A6: the one-time, seed_state-gated backfill, against real Postgres. Proves
// the "Imported adjustment" rows survive a flush + reload on their right
// owners (value slot, saving throw, skill, speed) and that the derived
// sheet then shows the pre-backfill stored numbers.
// B2a: version 2 adds the ability-score rows of imported characters to a
// database that ran version 1, and touches nothing else.
// B2b: version 3 re-targets the one save a feat (Resilient) makes proficient.
@Import({ImportAdjustmentBackfillApplier.class, ImportAdjustmentService.class, SheetCalculator.class})
class ImportAdjustmentBackfillTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ImportAdjustmentBackfillApplier applier;
    @Autowired
    private SeedStateRepository seedStateRepository;
    @Autowired
    private SheetCalculator calculator;
    @Autowired
    private ImportAdjustmentService importAdjustmentService;

    private User owner;
    private Campaign campaign;
    private CharacterClass rogue;
    private SkillDefinition perceptionDef;

    @BeforeEach
    void seed() {
        owner = entityManager.persist(new User(null, "Owner", "owner@backfill.invalid", null, null, true, null));
        campaign = entityManager.persist(new Campaign("Backfill Campaign", "code-backfill",
                new ArrayList<>(List.of(owner)), owner, Collections.emptyList(),
                new SettingsEntity(null, "Backfill Campaign", false)));
        rogue = new CharacterClass(null, null, "Backfill Rogue", new ArrayList<>());
        rogue.setHitDie(Die.D8);
        rogue = entityManager.persist(rogue);
        SkillDefinition def = new SkillDefinition();
        def.setName("Backfill Perception");
        def.setMainAbility(Ability.WIS);
        perceptionDef = entityManager.persist(def);
        catalogueSeeded();
    }

    // The gate: the four SRD content seeds applied at their file's version.
    private void catalogueSeeded() {
        seedAt(SrdClassFeatureSeedApplier.SEED_NAME, SrdClassFeatureSeedApplier.DEFAULT_RESOURCE_PATH, 0);
        seedAt(SrdSubclassSeedApplier.SEED_NAME, SrdSubclassSeedApplier.DEFAULT_RESOURCE_PATH, 0);
        seedAt(SrdSpeciesSeedApplier.SEED_NAME, SrdSpeciesSeedApplier.DEFAULT_RESOURCE_PATH, 0);
        seedAt(SrdFeatSeedApplier.SEED_NAME, SrdFeatSeedApplier.DEFAULT_RESOURCE_PATH, 0);
        seedStateRepository.deleteById("import-adjustments");
        seedStateRepository.flush();
    }

    private void seedAt(String name, String resourcePath, int offset) {
        int fileVersion = ImportAdjustmentBackfillApplier.seedFileVersion(resourcePath);
        assertThat(fileVersion).isPositive();
        seedStateRepository.save(new SeedState(name, fileVersion + offset));
    }

    // Level 1 d8, CON +1 -> derived PB 2, max HP 9, STR save 0, Perception 1 + 2,
    // walking 30 -- every stored column below deliberately differs from that.
    private Character importedCharacter(String name) {
        Character c = new Character();
        c.setImported(true);
        c.setCampaignId(campaign.getId());
        c.setOwnerId(owner.getId());
        c.setName(name);
        c.setStrength(10);
        c.setDexterity(14);
        c.setConstitution(12);
        c.setIntelligence(10);
        c.setWisdom(13);
        c.setCharisma(8);
        c.setProficiencyBonus(5);
        c.setSavingThrowStrength(10);
        c.setSavingThrowDexterity(2);
        c.setSavingThrowConstitution(1);
        c.setSavingThrowIntelligence(0);
        c.setSavingThrowWisdom(1);
        c.setSavingThrowCharisma(-1);
        c.setMaxHp(50);
        entry(c, rogue, 1, true);
        CharacterSkill perception = skill(c, perceptionDef, ProficencyLevel.FULL);
        // A player-owned (non-adjustment) skill row: derived 8 vs pre-epic 1 + 5 = 6.
        manualSkillMod(perception, ModificationType.BONUS, 2);
        SpeedEntry walking = speedEntry(c, SpeedType.WALKING, 30);
        // A player-owned speed row: derived 40 vs pre-epic 30.
        SpeedModification boots = new SpeedModification();
        boots.setSpeedEntry(walking);
        boots.setType(ModificationType.BONUS);
        boots.setOrigin(ModificationOrigin.MANUAL);
        boots.setValue(10);
        boots.setLabel("Boots");
        walking.getModifications().add(boots);
        return entityManager.persist(c);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static Stream<Modification> adjustmentRows(Character c) {
        List<Modification> all = new ArrayList<>(c.getValueModifications());
        all.addAll(c.getSavingThrowModifications());
        c.getSkills().forEach(s -> all.addAll(s.getModifications()));
        c.getSpeeds().forEach(s -> all.addAll(s.getModifications()));
        c.getSenses().forEach(s -> all.addAll(s.getModifications()));
        return all.stream().filter(m -> ImportAdjustmentService.LABEL.equals(m.getLabel()));
    }

    @Test
    void backfillPersistsAdjustmentsOnTheirOwnersAndPreservesStoredNumbers() {
        Long id = importedCharacter("Persisted").getId();
        flushAndClear();

        Character before = entityManager.find(Character.class, id);
        ImportedValues targets = ImportedValues.fromStoredColumns(before);
        int targetPb = targets.proficiencyBonus();
        int targetMaxHp = targets.maxHp();
        int targetStrSave = targets.savingThrows().get(Ability.STR);
        int targetPerception = targets.skills().values().iterator().next();
        int targetWalking = targets.speeds().get(SpeedType.WALKING);
        assertThat(targetPb).isEqualTo(5);
        assertThat(targetMaxHp).isEqualTo(50);
        assertThat(targetStrSave).isEqualTo(10);
        assertThat(targetPerception).isEqualTo(6);
        assertThat(targetWalking).isEqualTo(30);

        applier.apply();
        flushAndClear();

        Character reloaded = entityManager.find(Character.class, id);
        assertThat(reloaded.getValueModifications())
                .filteredOn(m -> ImportAdjustmentService.LABEL.equals(m.getLabel()))
                .extracting(m -> m.getSlot())
                .containsExactlyInAnyOrder(AdjustableValue.PROFICIENCY_BONUS, AdjustableValue.MAX_HP);
        assertThat(reloaded.getSavingThrowModifications())
                .filteredOn(m -> ImportAdjustmentService.LABEL.equals(m.getLabel()))
                .extracting(m -> m.getAbility())
                .contains(Ability.STR);
        CharacterSkill perception = reloaded.getSkills().iterator().next();
        assertThat(perception.getModifications())
                .filteredOn(m -> ImportAdjustmentService.LABEL.equals(m.getLabel())).hasSize(1);
        assertThat(reloaded.getSpeeds().get(0).getModifications())
                .filteredOn(m -> ImportAdjustmentService.LABEL.equals(m.getLabel())).hasSize(1);
        // The player's own rows are untouched.
        assertThat(perception.getModifications()).hasSize(2);
        assertThat(reloaded.getSpeeds().get(0).getModifications()).hasSize(2);

        DerivedSheet sheet = calculator.derive(reloaded);
        assertThat(sheet.proficiencyBonus().value()).isEqualTo(targetPb);
        assertThat(sheet.maxHp().value()).isEqualTo(targetMaxHp);
        assertThat(sheet.savingThrows().get(Ability.STR).value()).isEqualTo(targetStrSave);
        assertThat(sheet.skills().get(perception).value()).isEqualTo(targetPerception);
        assertThat(sheet.speeds()).filteredOn(e -> e.type() == SpeedType.WALKING)
                .singleElement().satisfies(e -> assertThat(e.derived().value()).isEqualTo(targetWalking));

        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    @Test
    void secondRunIsSkippedAndLaterCharactersAreLeftAlone() {
        Long first = importedCharacter("First").getId();
        flushAndClear();
        applier.apply();
        flushAndClear();
        long afterFirstRun = adjustmentRows(entityManager.find(Character.class, first)).count();
        assertThat(afterFirstRun).isGreaterThan(0);

        Long late = importedCharacter("Late").getId();
        flushAndClear();
        applier.apply();
        flushAndClear();

        assertThat(adjustmentRows(entityManager.find(Character.class, first)).count()).isEqualTo(afterFirstRun);
        assertThat(adjustmentRows(entityManager.find(Character.class, late)).count()).isZero();
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    // ---- gate: never run against a partial catalogue (seeders log and
    // swallow their failures, so order alone proves nothing) ----

    private void assertSkipped(Long id) {
        applier.apply();
        flushAndClear();
        assertThat(adjustmentRows(entityManager.find(Character.class, id)).count()).isZero();
        assertThat(seedStateRepository.findById("import-adjustments")).isEmpty();
    }

    @Test
    void skipsWhileASeedRowIsMissing() {
        Long id = importedCharacter("Missing").getId();
        seedStateRepository.deleteById(SrdSpeciesSeedApplier.SEED_NAME);
        flushAndClear();

        assertSkipped(id);
    }

    @Test
    void skipsWhileASeedRowIsBehindItsFile() {
        Long id = importedCharacter("Behind").getId();
        seedAt(SrdFeatSeedApplier.SEED_NAME, SrdFeatSeedApplier.DEFAULT_RESOURCE_PATH, -1);
        flushAndClear();

        assertSkipped(id);
    }

    @Test
    void runsWhenEverySeedIsCurrentOrAhead() {
        Long id = importedCharacter("Current").getId();
        seedAt(SrdSubclassSeedApplier.SEED_NAME, SrdSubclassSeedApplier.DEFAULT_RESOURCE_PATH, 1);
        flushAndClear();

        applier.apply();
        flushAndClear();

        assertThat(adjustmentRows(entityManager.find(Character.class, id)).count()).isGreaterThan(0);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    // ---- B2a: version 2 ----------------------------------------------------

    private Species persistSpecies(String name) {
        Species species = entityManager.persist(new Species(null, null, null, name));
        entityManager.flush();
        return species;
    }

    // What species seed v5 brings the Hill Dwarf: CON +2 and WIS +1.
    private void addScoreIncreases(Long speciesId) {
        Species species = entityManager.find(Species.class, speciesId);
        Feature trait = feature("Ability Score Increase", 1, passive("Ability Score Increase",
                onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.BONUS, 2)),
                onValue(AdjustableValue.WISDOM, flat(ModificationType.BONUS, 1))));
        species.adopt(trait);
        species.getFeatures().add(trait);
        entityManager.persist(trait);
        flushAndClear();
    }

    private Long importedWith(String name, Long speciesId) {
        Character c = importedCharacter(name);
        c.setLinkedSpecies(entityManager.find(Species.class, speciesId));
        flushAndClear();
        return c.getId();
    }

    // Created in the editor: only inputs are stored, plus one skill pick (Part B1).
    private Long nativeWith(String name, Long speciesId) {
        CharacterClass cls = entityManager.find(CharacterClass.class, rogue.getId());
        Feature skills = pickCount(feature("Backfill Skills", 1), 1, 1);
        skills.setKind(FeatureKind.CHOICE);
        skills.setSelectionType(SelectionType.PROFICIENCY);
        skills.setProficiencyCategory(ProficiencyCategory.SKILL);
        cls.adopt(skills);
        cls.getFeatures().add(skills);
        entityManager.persist(skills);

        SkillDefinition perception = entityManager.find(SkillDefinition.class, perceptionDef.getId());
        Character c = new Character();
        c.setCampaignId(campaign.getId());
        c.setOwnerId(owner.getId());
        c.setName(name);
        c.setStrength(10);
        c.setDexterity(14);
        c.setConstitution(12);
        c.setIntelligence(10);
        c.setWisdom(13);
        c.setCharisma(8);
        c.setLinkedSpecies(entityManager.find(Species.class, speciesId));
        entry(c, cls, 1, true);
        skill(c, perception, ProficencyLevel.NONE);
        c.getPicks().add(CharacterPick.skill(c, skills, perception));
        speedEntry(c, SpeedType.WALKING, 30);
        entityManager.persist(c);
        flushAndClear();
        return c.getId();
    }

    private void versionOneApplied() {
        seedStateRepository.save(new SeedState("import-adjustments", 1));
        flushAndClear();
    }

    // Every number the sheet shows, freshly loaded.
    private Map<String, Integer> shown(Long id) {
        entityManager.clear();
        DerivedSheet sheet = calculator.derive(entityManager.find(Character.class, id));
        Map<String, Integer> out = new LinkedHashMap<>();
        sheet.abilityScores().forEach((ability, d) -> out.put("score " + ability, d.value()));
        out.put("proficiency bonus", sheet.proficiencyBonus().value());
        sheet.savingThrows().forEach((ability, d) -> out.put("save " + ability, d.value()));
        sheet.skills().forEach((skill, d) -> out.put("skill " + skill.getSkillDefinition().getName(), d.value()));
        out.put("initiative", sheet.initiative().value());
        out.put("armor class", sheet.armorClass().value());
        out.put("max hp", sheet.maxHp().value());
        out.put("passive perception", sheet.passivePerception().value());
        out.put("passive insight", sheet.passiveInsight().value());
        out.put("passive investigation", sheet.passiveInvestigation().value());
        sheet.speeds().forEach(e -> out.put("speed " + e.type(), e.derived().value()));
        entityManager.clear();
        return out;
    }

    // Table, row id and value of every "Imported adjustment" row.
    private List<String> adjustmentKeys(Long id) {
        entityManager.clear();
        List<String> keys = adjustmentRows(entityManager.find(Character.class, id))
                .map(m -> m.getClass().getSimpleName() + "#" + m.getId() + "=" + m.getValue())
                .sorted().toList();
        entityManager.clear();
        return keys;
    }

    // "SLOT value" of every adjustment on one of the six scores.
    private List<String> scoreRows(Long id) {
        entityManager.clear();
        return entityManager.find(Character.class, id).getValueModifications().stream()
                .filter(m -> ImportAdjustmentService.LABEL.equals(m.getLabel()))
                .filter(m -> m.getSlot().ordinal() <= AdjustableValue.CHARISMA.ordinal())
                .map(m -> m.getSlot() + " " + m.getValue())
                .sorted().toList();
    }

    @Test
    void versionOneDatabaseGetsScoreRowsOnly() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        Long id = importedWith("Version One", dwarf);
        // Version 1 ran when the species had no score increase; since then the
        // player deleted the saving-throw adjustment in the editor.
        Character atVersionOne = entityManager.find(Character.class, id);
        importAdjustmentService.apply(atVersionOne, ImportedValues.fromStoredColumns(atVersionOne));
        assertThat(atVersionOne.getSavingThrowModifications().removeIf(ImportAdjustmentService::isAdjustment)).isTrue();
        versionOneApplied();
        List<String> rowsBefore = adjustmentKeys(id);
        Map<String, Integer> shownBefore = shown(id);
        assertThat(rowsBefore).hasSize(4);
        assertThat(shownBefore).containsEntry("score CON", 12).containsEntry("score WIS", 13)
                .containsEntry("save STR", 0);
        // Seed v5: without the backfill the sheet would move.
        addScoreIncreases(dwarf);
        assertThat(shown(id)).containsEntry("score CON", 14).containsEntry("score WIS", 14);

        applier.apply();
        flushAndClear();

        assertThat(scoreRows(id)).containsExactly("CONSTITUTION -2", "WISDOM -1");
        assertThat(adjustmentKeys(id)).hasSize(6).containsAll(rowsBefore);
        assertThat(entityManager.find(Character.class, id).getSavingThrowModifications()).isEmpty();
        assertThat(shown(id)).isEqualTo(shownBefore);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    // Final-review ruling: right below 20 the whole increase is offset (the
    // row sits inside the cap); at 20 the increase has no effect and needs no row.
    @Test
    void versionOneDatabaseKeepsHighScoresAsTheyAre() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        Long id = importedWith("High Scores", dwarf);
        Character atVersionOne = entityManager.find(Character.class, id);
        atVersionOne.setConstitution(19);
        atVersionOne.setSavingThrowConstitution(4);
        atVersionOne.setWisdom(20);
        atVersionOne.setSavingThrowWisdom(5);
        importAdjustmentService.apply(atVersionOne, ImportedValues.fromStoredColumns(atVersionOne));
        versionOneApplied();
        List<String> rowsBefore = adjustmentKeys(id);
        Map<String, Integer> shownBefore = shown(id);
        assertThat(shownBefore).containsEntry("score CON", 19).containsEntry("score WIS", 20);
        // Seed v5: without the backfill CON would move to 20.
        addScoreIncreases(dwarf);
        assertThat(shown(id)).containsEntry("score CON", 20).containsEntry("score WIS", 20);

        applier.apply();
        flushAndClear();

        assertThat(scoreRows(id)).containsExactly("CONSTITUTION -2");
        assertThat(adjustmentKeys(id)).hasSize(rowsBefore.size() + 1).containsAll(rowsBefore);
        assertThat(shown(id)).isEqualTo(shownBefore);
    }

    // Final-review ruling: a row the player put on a score keeps its effect;
    // the sheet showed stored + that row before the run and still does.
    @Test
    void versionOneDatabaseKeepsThePlayersOwnScoreRow() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        Long id = importedWith("Own Score Row", dwarf);
        Character atVersionOne = entityManager.find(Character.class, id);
        manualValueMod(atVersionOne, AdjustableValue.CONSTITUTION, ModificationType.BONUS, 2).setLabel("Belt");
        importAdjustmentService.apply(atVersionOne, ImportedValues.fromStoredColumns(atVersionOne));
        versionOneApplied();
        List<String> rowsBefore = adjustmentKeys(id);
        Map<String, Integer> shownBefore = shown(id);
        assertThat(scoreRows(id)).isEmpty();
        assertThat(shownBefore).containsEntry("score CON", 14).containsEntry("score WIS", 13);
        // Seed v5: without the backfill the sheet would move.
        addScoreIncreases(dwarf);
        assertThat(shown(id)).containsEntry("score CON", 16).containsEntry("score WIS", 14);

        applier.apply();
        flushAndClear();

        assertThat(scoreRows(id)).containsExactly("CONSTITUTION -2", "WISDOM -1");
        assertThat(adjustmentKeys(id)).hasSize(rowsBefore.size() + 2).containsAll(rowsBefore);
        assertThat(entityManager.find(Character.class, id).getValueModifications())
                .filteredOn(m -> "Belt".equals(m.getLabel()))
                .extracting(m -> m.getSlot() + " " + m.getValue()).containsExactly("CONSTITUTION 2");
        assertThat(shown(id)).isEqualTo(shownBefore);
    }

    @Test
    void nativeCharactersAreNotTouched() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        addScoreIncreases(dwarf);
        Long id = nativeWith("Native", dwarf);
        versionOneApplied();
        Map<String, Integer> shownBefore = shown(id);
        // The species increase and the skill pick both show: WIS 14 -> +2, proficient +2.
        assertThat(shownBefore).containsEntry("score CON", 14).containsEntry("score WIS", 14)
                .containsEntry("skill Backfill Perception", 4);

        applier.apply();
        flushAndClear();

        assertThat(adjustmentRows(entityManager.find(Character.class, id)).count()).isZero();
        assertThat(shown(id)).isEqualTo(shownBefore);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    // P8: a database that never ran version 1.
    @Test
    void freshDatabaseRunsTheFullComputationForImportedCharacters() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        addScoreIncreases(dwarf);
        Long importedId = importedWith("Fresh Imported", dwarf);
        Long nativeId = nativeWith("Fresh Native", dwarf);
        Map<String, Integer> nativeBefore = shown(nativeId);
        assertThat(seedStateRepository.findById("import-adjustments")).isEmpty();

        applier.apply();
        flushAndClear();

        assertThat(scoreRows(importedId)).containsExactly("CONSTITUTION -2", "WISDOM -1");
        assertThat(entityManager.find(Character.class, importedId).getValueModifications())
                .filteredOn(m -> ImportAdjustmentService.LABEL.equals(m.getLabel()))
                .extracting(m -> m.getSlot())
                .containsExactlyInAnyOrder(AdjustableValue.CONSTITUTION, AdjustableValue.WISDOM,
                        AdjustableValue.PROFICIENCY_BONUS, AdjustableValue.MAX_HP);
        // The stored columns: scores, PB 5, max HP 50, STR save 10, Perception 1 + 5, walking 30.
        assertThat(shown(importedId)).containsEntry("score CON", 12).containsEntry("score WIS", 13)
                .containsEntry("proficiency bonus", 5).containsEntry("max hp", 50)
                .containsEntry("save STR", 10).containsEntry("save CON", 1).containsEntry("save WIS", 1)
                .containsEntry("skill Backfill Perception", 6).containsEntry("speed WALKING", 30);
        assertThat(adjustmentRows(entityManager.find(Character.class, nativeId)).count()).isZero();
        assertThat(shown(nativeId)).isEqualTo(nativeBefore);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    @Test
    void waitsForTheSeeds() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        addScoreIncreases(dwarf);
        Long id = importedWith("Waiting", dwarf);
        versionOneApplied();
        seedAt(SrdSpeciesSeedApplier.SEED_NAME, SrdSpeciesSeedApplier.DEFAULT_RESOURCE_PATH, -1);
        flushAndClear();

        applier.apply();
        flushAndClear();

        assertThat(adjustmentRows(entityManager.find(Character.class, id)).count()).isZero();
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(1));
    }

    @Test
    void secondRunDoesNothing() {
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        addScoreIncreases(dwarf);
        Long id = importedWith("Twice", dwarf);
        versionOneApplied();
        applier.apply();
        flushAndClear();
        List<String> rows = adjustmentKeys(id);
        Map<String, Integer> shown = shown(id);
        assertThat(rows).hasSize(2);

        applier.apply();
        flushAndClear();
        assertThat(adjustmentKeys(id)).isEqualTo(rows);

        // Even if the version row were lost, the score pass adds nothing twice.
        versionOneApplied();
        applier.apply();
        flushAndClear();

        assertThat(adjustmentKeys(id)).isEqualTo(rows);
        assertThat(shown(id)).isEqualTo(shown);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    // ---- B2b F15: version 3 ------------------------------------------------

    // Resilient as the feat seed v3 had it: the ability pick grants no save yet.
    private Feat persistResilient() {
        Feat feat = new Feat(null, null, "Backfill Resilient");
        Feature ability = new Feature();
        ability.setName("Ability Score Increase");
        ability.setLevel(1);
        ability.setKind(FeatureKind.CHOICE);
        ability.setSelectionType(SelectionType.ABILITY);
        ability.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        ability.getSelectionAbilities().addAll(List.of(Ability.values()));
        ability.getPickCounts().add(new FeaturePickCount(null, ability, 1, 1));
        feat.adopt(ability);
        feat.getFeatures().add(ability);
        feat = entityManager.persist(feat);
        entityManager.flush();
        return feat;
    }

    // The PDF lists Resilient for the character (an unattached row), with this pick.
    private void giveResilient(Long characterId, Feat feat, Ability picked) {
        Character c = entityManager.find(Character.class, characterId);
        Feat resilient = entityManager.find(Feat.class, feat.getId());
        CharacterFeat row = new CharacterFeat(null, c, resilient.getName(), resilient, 0);
        row.getPicks().add(CharacterFeatPick.ability(row, resilient.getFeatures().get(0), picked));
        c.getFeats().add(row);
        flushAndClear();
    }

    // The feat seed that makes the pick grant the saving throw (feat seed v4).
    private void seedGrantsTheSave(Feat feat) {
        entityManager.find(Feature.class, feat.getFeatures().get(0).getId()).setGrantsSavingThrow(true);
        flushAndClear();
    }

    private void versionTwoApplied() {
        seedStateRepository.save(new SeedState("import-adjustments", 2));
        flushAndClear();
    }

    private static boolean isSaveRow(String key) {
        return key.startsWith("SavingThrowModification#");
    }

    private List<String> saveRows(Long id) {
        return adjustmentKeys(id).stream().filter(ImportAdjustmentBackfillTest::isSaveRow).toList();
    }

    // The imported STR save is the stored 10; the feat's proficiency adds PB 5.
    @Test
    void versionTwoDatabaseGetsTheSaveRetargetOnly() {
        Feat resilient = persistResilient();
        Long id = importedCharacter("Version Two").getId();
        flushAndClear();
        giveResilient(id, resilient, Ability.STR);
        Character atVersionTwo = entityManager.find(Character.class, id);
        importAdjustmentService.apply(atVersionTwo, ImportedValues.fromStoredColumns(atVersionTwo));
        versionTwoApplied();
        List<String> rowsBefore = adjustmentKeys(id);
        Map<String, Integer> shownBefore = shown(id);
        assertThat(shownBefore).containsEntry("save STR", 10).containsEntry("proficiency bonus", 5);
        assertThat(saveRows(id)).hasSize(1);
        // Feat seed v4: without the backfill the sheet would move.
        seedGrantsTheSave(resilient);
        assertThat(shown(id)).containsEntry("save STR", 15);

        applier.apply();
        flushAndClear();

        assertThat(shown(id)).isEqualTo(shownBefore);
        assertThat(saveRows(id)).singleElement().asString().endsWith("=5");
        assertThat(adjustmentKeys(id).stream().filter(k -> !isSaveRow(k)).toList())
                .isEqualTo(rowsBefore.stream().filter(k -> !isSaveRow(k)).toList());
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    // P9: the missing steps run in sequence -- score rows, then the save.
    @Test
    void versionOneDatabaseGetsScoresThenSaves() {
        Feat resilient = persistResilient();
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        Long id = importedWith("Version One Resilient", dwarf);
        giveResilient(id, resilient, Ability.STR);
        Character atVersionOne = entityManager.find(Character.class, id);
        importAdjustmentService.apply(atVersionOne, ImportedValues.fromStoredColumns(atVersionOne));
        versionOneApplied();
        Map<String, Integer> shownBefore = shown(id);
        assertThat(shownBefore).containsEntry("score CON", 12).containsEntry("save STR", 10);
        // Species seed v5 and feat seed v4: without the backfill the sheet would move.
        addScoreIncreases(dwarf);
        seedGrantsTheSave(resilient);
        assertThat(shown(id)).containsEntry("score CON", 14).containsEntry("save STR", 15);

        applier.apply();
        flushAndClear();

        assertThat(scoreRows(id)).contains("CONSTITUTION -2", "WISDOM -1");
        assertThat(saveRows(id)).singleElement().asString().endsWith("=5");
        assertThat(shown(id)).isEqualTo(shownBefore);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    @Test
    void freshDatabaseRunsTheFullComputationWithTheFeatSave() {
        Feat resilient = persistResilient();
        seedGrantsTheSave(resilient);
        Long id = importedCharacter("Fresh Resilient").getId();
        flushAndClear();
        giveResilient(id, resilient, Ability.STR);
        assertThat(seedStateRepository.findById("import-adjustments")).isEmpty();

        applier.apply();
        flushAndClear();

        // The stored columns: STR save 10, proficiency bonus 5.
        assertThat(shown(id)).containsEntry("save STR", 10).containsEntry("proficiency bonus", 5);
        assertThat(saveRows(id)).singleElement().asString().endsWith("=5");
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    @Test
    void versionThreeLeavesNativeCharactersAlone() {
        Feat resilient = persistResilient();
        seedGrantsTheSave(resilient);
        Long dwarf = persistSpecies("Backfill Hill Dwarf").getId();
        Long id = nativeWith("Native Resilient", dwarf);
        giveResilient(id, resilient, Ability.STR);
        versionTwoApplied();
        Map<String, Integer> shownBefore = shown(id);
        assertThat(shownBefore).containsEntry("save STR", 2); // PB 2, STR 10 + 1

        applier.apply();
        flushAndClear();

        assertThat(adjustmentRows(entityManager.find(Character.class, id)).count()).isZero();
        assertThat(shown(id)).isEqualTo(shownBefore);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }

    @Test
    void waitsForTheFeatSeed() {
        Feat resilient = persistResilient();
        Long id = importedCharacter("Waiting For Feats").getId();
        flushAndClear();
        giveResilient(id, resilient, Ability.STR);
        Character atVersionTwo = entityManager.find(Character.class, id);
        importAdjustmentService.apply(atVersionTwo, ImportedValues.fromStoredColumns(atVersionTwo));
        versionTwoApplied();
        List<String> rowsBefore = adjustmentKeys(id);
        seedGrantsTheSave(resilient);
        seedAt(SrdFeatSeedApplier.SEED_NAME, SrdFeatSeedApplier.DEFAULT_RESOURCE_PATH, -1);
        flushAndClear();

        applier.apply();
        flushAndClear();

        assertThat(adjustmentKeys(id)).isEqualTo(rowsBefore);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(2));
    }

    // Even if the version row were lost, the save is retargeted to the same value.
    @Test
    void secondRunOfVersionThreeDoesNothing() {
        Feat resilient = persistResilient();
        Long id = importedCharacter("Resilient Twice").getId();
        flushAndClear();
        giveResilient(id, resilient, Ability.STR);
        Character atVersionTwo = entityManager.find(Character.class, id);
        importAdjustmentService.apply(atVersionTwo, ImportedValues.fromStoredColumns(atVersionTwo));
        versionTwoApplied();
        seedGrantsTheSave(resilient);
        applier.apply();
        flushAndClear();
        Map<String, Integer> shown = shown(id);
        List<String> valuesAfterFirst = adjustmentKeys(id).stream().map(k -> k.substring(k.indexOf('='))).sorted().toList();

        applier.apply();
        flushAndClear();
        assertThat(adjustmentKeys(id).stream().map(k -> k.substring(k.indexOf('='))).sorted().toList())
                .isEqualTo(valuesAfterFirst);

        versionTwoApplied();
        applier.apply();
        flushAndClear();

        assertThat(adjustmentKeys(id).stream().map(k -> k.substring(k.indexOf('='))).sorted().toList())
                .isEqualTo(valuesAfterFirst);
        assertThat(saveRows(id)).hasSize(1);
        assertThat(shown(id)).isEqualTo(shown);
        assertThat(seedStateRepository.findById("import-adjustments")).get()
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(3));
    }
}

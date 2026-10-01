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
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.entities.CharacterClass;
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
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.entry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualSkillMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.speedEntry;

// A6: the one-time, seed_state-gated backfill, against real Postgres. Proves
// the "Imported adjustment" rows survive a flush + reload on their right
// owners (value slot, saving throw, skill, speed) and that the derived
// sheet then shows the pre-backfill stored numbers.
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
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(1));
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
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(1));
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
                .satisfies(s -> assertThat(s.getVersion()).isEqualTo(1));
    }
}

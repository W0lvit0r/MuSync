package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.startup.SeedSpeciesFile.Entry;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedModification;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.startup.SrdSpellSeedApplier;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ValueSource;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

// SrdSpeciesSeedApplier against real, Flyway-migrated Postgres (the unique
// keys on feature_use_rows / feature_pick_counts / source_key and the V35
// text columns are exactly what H2 can't prove). Every test but the rollback
// one runs inside @DataJpaTest's per-method transaction and builds its
// appliers with `new` (see SrdSpellSeederTest for why that is fine).
//
// No @Import and no extra properties on purpose: this class shares the plain
// PostgresMigrationTestBase context and its pool instead of adding one more
// to the shared container's max_connections (a separate context made the
// full suite fail with "too many clients"). The rollback test gets its real
// transaction boundary from a TransactionTemplate instead of a proxied bean.
class SrdSpeciesSeederTest extends PostgresMigrationTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ROLLBACK_KEY = "zzz-rollback-species";

    @Autowired
    private SpeciesRepository speciesRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private CharacterClassRepository classRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private SeedStateRepository seedStateRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private JdbcTemplate jdbc;

    // Only the NOT_SUPPORTED rollback test can leave rows behind, and only if
    // the rollback regressed: clean its fixture up so the shared container
    // doesn't keep it across runs.
    @AfterEach
    void cleanUpRollbackArtifacts() {
        speciesRepository.findBySourceKey(ROLLBACK_KEY).ifPresent(speciesRepository::delete);
        if (seedStateRepository.existsById(SrdSpeciesSeedApplier.SEED_NAME)
                && speciesRepository.findBySourceKey("dwarf").isEmpty()) {
            seedStateRepository.deleteById(SrdSpeciesSeedApplier.SEED_NAME);
        }
    }

    private static Resource resourceOf(SeedSpeciesFile file) {
        try {
            return new ByteArrayResource(MAPPER.writeValueAsBytes(file));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static SeedSpeciesFile unknownSkillFile() {
        SeedModification unknownSkill = new SeedModification(ModificationTargetType.SKILL, null, "Not A Real Skill",
                null, null, null, ModificationType.BONUS, ValueSource.PROFICIENCY_BONUS, null, null, "label");
        SeedFeature feature = new SeedFeature(ROLLBACK_KEY + ".keen", "Keen", 1, FeatureKind.GRANTED, "desc",
                null, null, List.of(), List.of(),
                List.of(new SeedPassive("Keen", "desc", List.of(unknownSkill), List.of(), List.of(), List.of())), null);
        return new SeedSpeciesFile(1, "test", "test", List.of(new Entry(ROLLBACK_KEY, "Zzz Rollback Species", null,
                true, "desc", CreatureType.HUMANOID, List.of(SizeEnum.MEDIUM), List.of(), List.of(feature))));
    }

    private static int realFileVersion() {
        try (var in = new ClassPathResource("seed/srd-species.json").getInputStream()) {
            return MAPPER.readTree(in).get("version").asInt();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // What production has in place before the species seeder runs: skills
    // (SkillDefinitionSeeder, order -1), the global classes (order 0; the
    // spell seed links each spell to its classes) and the global spells
    // (order 3).
    private void seedPrerequisites() {
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        new GlobalClassSeeder(classRepository).onStartup();
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();
    }

    private SrdSpeciesSeedApplier realApplier() {
        return new SrdSpeciesSeedApplier(speciesRepository, classRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository), seedStateRepository);
    }

    // ANALYZE after the flush: every row here was inserted inside the test's
    // uncommitted transaction, so without it the planner still thinks the
    // feature tables are empty. A re-apply's nested SUBSELECT collection loads
    // (Feature.options -> options -> pick counts) then get nested-loop plans
    // that can run for hours. Production re-applies only on a version bump,
    // long after autovacuum has analyzed the tables.
    private void flushAndClear() {
        entityManager.flush();
        entityManager.createNativeQuery("ANALYZE").executeUpdate();
        entityManager.clear();
    }

    private Species species(String key) {
        return speciesRepository.findBySourceKey(key).orElseThrow();
    }

    private static Feature feature(Species species, String key) {
        return species.getFeatures().stream().filter(f -> key.equals(f.getSourceKey())).findFirst().orElseThrow();
    }

    private List<Species> globals() {
        return speciesRepository.findByCampaignIdIsNullOrderByIdAsc();
    }

    private Map<String, Long> featureIdsBySourceKey() {
        return globals().stream().flatMap(s -> s.getFeatures().stream())
                .flatMap(f -> Stream.concat(Stream.of(f), f.getOptions().stream()))
                .collect(Collectors.toMap(Feature::getSourceKey, Feature::getId));
    }

    @Test
    void appliesTheRealFileEndToEnd() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();

        assertThat(seedStateRepository.findById(SrdSpeciesSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion());
        assertThat(globals()).hasSize(19);
        assertThat(species("dwarf").getFeatures()).isEmpty();
        assertThat(species("hill-dwarf").getParent().getSourceKey()).isEqualTo("dwarf");
        assertThat(species("human").getParent()).isNull();

        // Darkvision: a SENSE modification of 60.
        ModificationEffect darkvision = feature(species("hill-dwarf"), "hill-dwarf.darkvision")
                .getPassives().get(0).getModificationEffects().get(0);
        assertThat(darkvision.getSenseType()).isEqualTo(SenseType.DARKVISION);
        assertThat(darkvision.getFlatValue()).isEqualTo(60);

        // Keen Senses: derived-sheet-values converted the old S2 Perception
        // bonus into a real SKILL proficiency grant -- no SKILL modification
        // left, one FULL grant resolved to the real SkillDefinition.
        Passive keen = feature(species("high-elf"), "high-elf.keen-senses").getPassives().get(0);
        assertThat(keen.getModificationEffects())
                .noneMatch(m -> m.getTargetType() == ModificationTargetType.SKILL);
        assertThat(keen.getProficiencyEffects()).singleElement().satisfies(grant -> {
            assertThat(grant.getCategory()).isEqualTo(ProficiencyCategory.SKILL);
            assertThat(grant.getSkillDefinition().getName()).isEqualTo("Perception");
            assertThat(grant.getLevel()).isEqualTo(ProficencyLevel.FULL);
            assertThat(grant.getValue()).isNull();
            assertThat(grant.isFirstClassOnly()).isFalse();
        });

        // Languages and Dwarven Toughness (A7/A8).
        assertThat(feature(species("hill-dwarf"), "hill-dwarf.languages").getPassives().get(0).getProficiencyEffects())
                .extracting(ProficiencyEffect::getValue).containsExactlyInAnyOrder("COMMON", "DWARVISH");
        ModificationEffect toughness = feature(species("hill-dwarf"), "hill-dwarf.dwarven-toughness")
                .getPassives().get(0).getModificationEffects().get(0);
        assertThat(toughness.getAdjustableValue()).isEqualTo(AdjustableValue.MAX_HP);
        assertThat(toughness.getValueSource()).isEqualTo(ValueSource.LEVEL);

        // Infernal Legacy from level 3: Hellish Rebuke, once per long rest.
        Feature rebuke = feature(species("tiefling"), "tiefling.infernal-legacy-hellish-rebuke");
        assertThat(rebuke.getLevel()).isEqualTo(3);
        SpellEffect rebukeSpell = rebuke.getPassives().get(0).getSpellEffects().get(0);
        assertThat(rebukeSpell.getSpell().getName()).isEqualTo("Hellish Rebuke");
        assertThat(rebukeSpell.getAccessType()).isEqualTo(SpellAccessType.LIMITED);
        assertThat(species("tiefling").getSpellcastingAbilities()).containsExactly(org.wolvitor.enums.Ability.CHA);

        // S4: Draconic Ancestry is a CHOICE of 10 options, each with a breath
        // weapon whose damage scales at levels 6/11/16 (S3).
        Feature ancestry = feature(species("dragonborn"), "dragonborn.draconic-ancestry");
        assertThat(ancestry.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(ancestry.getPickCounts()).hasSize(1);
        assertThat(ancestry.getOptions()).hasSize(10).allSatisfy(option -> {
            assertThat(option.getKind()).isEqualTo(FeatureKind.OPTION);
            Action breath = option.getActions().get(0);
            assertThat(breath.getDamages().get(0).getScalingRows()).hasSize(3);
        });

        // V35: SRD text over 255 characters is stored whole.
        assertThat(feature(species("dragonborn"), "dragonborn.breath-weapon").getDescription().length())
                .isGreaterThan(255);
    }

    // The C1 regression class of test: re-applying the same content (so every
    // use row, pick count and selection ability keeps its unique key) must
    // not trip a unique constraint, and ids must stay stable (D13).
    @Test
    void reapplyingTheRealFileKeepsIdsStableAndHitsNoUniqueKey() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();
        Map<String, Long> speciesIds = globals().stream().collect(Collectors.toMap(Species::getSourceKey, Species::getId));
        Map<String, Long> featureIds = featureIdsBySourceKey();
        int pickCounts = feature(species("variant-human"), "variant-human.ability-score-increase").getPickCounts().size();

        SeedState state = seedStateRepository.findById(SrdSpeciesSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);
        flushAndClear();

        assertThatCode(() -> realApplier().apply()).doesNotThrowAnyException();
        flushAndClear();

        assertThat(globals().stream().collect(Collectors.toMap(Species::getSourceKey, Species::getId))).isEqualTo(speciesIds);
        assertThat(featureIdsBySourceKey()).isEqualTo(featureIds);
        Feature asi = feature(species("variant-human"), "variant-human.ability-score-increase");
        assertThat(asi.getPickCounts()).hasSize(pickCounts);
        assertThat(asi.getSelectionAbilities()).hasSize(6);
        // Replaced, not duplicated.
        assertThat(feature(species("hill-dwarf"), "hill-dwarf.darkvision").getPassives()).hasSize(1);
    }

    @Test
    void theSameVersionIsSkipped() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();
        Species hill = species("hill-dwarf");
        hill.setDescription("edited after seeding");
        speciesRepository.save(hill);
        flushAndClear();

        realApplier().apply();
        flushAndClear();

        assertThat(species("hill-dwarf").getDescription()).isEqualTo("edited after seeding");
    }

    // Never deletes: a global species' feature that isn't in the file survives.
    @Test
    void aFeatureMissingFromTheFileIsNeverDeleted() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();
        Species hill = species("hill-dwarf");
        Feature extra = new Feature(null, null, 1, "not seeded", null, null, new ArrayList<>(), new ArrayList<>());
        extra.setName("Extra");
        hill.adopt(extra);
        hill.getFeatures().add(extra);
        speciesRepository.save(hill);
        SeedState state = seedStateRepository.findById(SrdSpeciesSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);
        flushAndClear();

        realApplier().apply();
        flushAndClear();

        assertThat(species("hill-dwarf").getFeatures()).extracting(Feature::getName).contains("Extra");
    }

    // Owner ruling S5: a homebrew species with a seeded global's name is
    // renamed once; any other homebrew species is untouched.
    @Test
    void aCollidingHomebrewSpeciesIsRenamedAndOthersAreUntouched() {
        seedPrerequisites();
        Species homebrewDwarf = speciesRepository.save(new Species(null, 77L, null, "Dwarf"));
        Species homebrewOther = speciesRepository.save(new Species(null, 77L, null, "Sky Kin"));
        flushAndClear();

        realApplier().apply();
        flushAndClear();

        assertThat(speciesRepository.findById(homebrewDwarf.getId()).orElseThrow().getName()).isEqualTo("Dwarf (Homebrew)");
        assertThat(speciesRepository.findById(homebrewDwarf.getId()).orElseThrow().getCampaignId()).isEqualTo(77L);
        assertThat(speciesRepository.findById(homebrewOther.getId()).orElseThrow().getName()).isEqualTo("Sky Kin");
        assertThat(species("dwarf").getName()).isEqualTo("Dwarf");
    }

    // A skill the database doesn't have must fail the whole apply: no species
    // written, seed_state not bumped, so the next boot retries (D12).
    // NOT_SUPPORTED so the rollback is a real one, observed from outside.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void anUnknownSkillRollsBackTheWholeApply() {
        // A doctored file whose one feature references a skill that doesn't
        // exist, applied inside a real transaction, as SrdSpeciesSeeder's
        // proxied call would be.
        SrdSpeciesSeedApplier failing = new SrdSpeciesSeedApplier(speciesRepository, classRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository), seedStateRepository,
                () -> resourceOf(unknownSkillFile()));
        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> failing.apply()))
                .hasMessageContaining("Not A Real Skill");

        assertThat(speciesRepository.findBySourceKey(ROLLBACK_KEY)).isEmpty();
        assertThat(seedStateRepository.findById(SrdSpeciesSeedApplier.SEED_NAME)).isEmpty();
    }

    // A newer version adds a feature to an existing species: its children
    // (here an action) must be written too, not dropped by a merge copy.
    @Test
    void aNewFeatureOnAnExistingSpeciesKeepsItsChildren() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();

        new SrdSpeciesSeedApplier(speciesRepository, classRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository),
                seedStateRepository, SeedFileWithNewFeature.of("seed/srd-species.json", "features", "sourceKey",
                "dwarf", "dwarf.seeder-probe", 1)).apply();
        flushAndClear();

        assertThat(species("dwarf").getFeatures()).filteredOn(f -> "dwarf.seeder-probe".equals(f.getSourceKey()))
                .singleElement().satisfies(f -> assertThat(f.getActions()).extracting(a -> a.getName())
                        .containsExactly(SeedFileWithNewFeature.ACTION_NAME));
    }

    // Character creation B1: the dwarves' tool choice is limited to three
    // artisan's tools, stored as enum constant names in file order.
    @Test
    void dwarfToolListIsSeeded() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();

        for (String key : List.of("hill-dwarf", "mountain-dwarf")) {
            Feature tool = feature(species(key), key + ".tool-proficiency");
            assertThat(tool.getProficiencyCategory()).as(key).isEqualTo(ProficiencyCategory.TOOL);
            assertThat(tool.getAllowedValues()).as(key).extracting(v -> v.getProficiencyValue())
                    .containsExactly("SMITHS_TOOLS", "BREWERS_SUPPLIES", "MASONS_TOOLS");
            assertThat(tool.getAllowedValues()).as(key).allSatisfy(v -> assertThat(v.getSkillDefinition()).isNull());
            assertThat(tool.getProficiencyLevel()).as(key).isNull();
            assertThat(tool.getClassScope()).as(key).isNull();
            assertThat(tool.isRequiresProficiency()).as(key).isFalse();
        }
        // An open choice keeps an empty list.
        assertThat(feature(species("half-elf"), "half-elf.skill-versatility").getAllowedValues()).isEmpty();
    }

    // Character creation B2a: a fixed species increase is a passive with one
    // flat BONUS per score, which the sheet derivation applies (capped at 20).
    @Test
    void speciesIncreaseIsSeededAsAnEffect() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();

        assertThat(feature(species("hill-dwarf"), "hill-dwarf.ability-score-increase").getPassives()).singleElement()
                .satisfies(passive -> {
                    assertThat(passive.getModificationEffects()).allSatisfy(m -> {
                        assertThat(m.getTargetType()).isEqualTo(ModificationTargetType.ADJUSTABLE_VALUE);
                        assertThat(m.getType()).isEqualTo(ModificationType.BONUS);
                        assertThat(m.getValueSource()).isEqualTo(ValueSource.FLAT);
                    });
                    assertThat(passive.getModificationEffects())
                            .extracting(ModificationEffect::getAdjustableValue, ModificationEffect::getFlatValue)
                            .containsExactly(tuple(AdjustableValue.CONSTITUTION, 2), tuple(AdjustableValue.WISDOM, 1));
                });
    }

    // character_picks cascades when a feature row is deleted (V37), so a
    // re-seed must keep updating the choice in place: an ability pick (V38)
    // is still there, on the same row, after a newer version.
    @Test
    void reseedKeepsExistingAbilityPicks() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();
        long choiceId = feature(species("variant-human"), "variant-human.ability-score-increase").getId();
        long characterId = jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Species Seed Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
        long pick = jdbc.queryForObject(
                "INSERT INTO character_picks (character_id, selection_feature_id, ability) VALUES (?, ?, 'DEX') RETURNING id",
                Long.class, characterId, choiceId);
        flushAndClear();

        new SrdSpeciesSeedApplier(speciesRepository, classRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository),
                seedStateRepository, realFileAtTheNextVersion()).apply();
        flushAndClear();

        assertThat(seedStateRepository.findById(SrdSpeciesSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion() + 1);
        assertThat(jdbc.queryForMap("SELECT selection_feature_id, ability FROM character_picks WHERE id = ?", pick))
                .containsEntry("selection_feature_id", choiceId).containsEntry("ability", "DEX");
        assertThat(feature(species("variant-human"), "variant-human.ability-score-increase").getId()).isEqualTo(choiceId);
    }

    // Character creation B3a: the High Elf's cantrip comes from the wizard
    // list -- the spell class resolves to the GLOBAL Wizard -- and is always
    // available (no restriction, no uses).
    @Test
    void speciesAndSubclassSpellClassIsResolved() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();

        Feature cantrip = feature(species("high-elf"), "high-elf.cantrip");
        assertThat(cantrip.getSelectionType()).isEqualTo(SelectionType.SPELLS);
        assertThat(cantrip.getSpellLevel()).isZero();
        assertThat(cantrip.getSpellClass().getSourceKey()).isEqualTo("wizard");
        assertThat(cantrip.getSpellClass().getCampaignId()).isNull();
    }

    @Test
    void spellChoiceSettingsAreSeeded() {
        seedPrerequisites();
        realApplier().apply();
        flushAndClear();

        Feature cantrip = feature(species("high-elf"), "high-elf.cantrip");
        assertThat(cantrip.isRitualOnly()).isFalse();
        assertThat(cantrip.isAttackRollOnly()).isFalse();
        assertThat(cantrip.getSpellAccess()).isNull();
        assertThat(cantrip.getSpellUses()).isNull();
        assertThat(cantrip.getSpellRegainAt()).isNull();
    }

    // The real file, unchanged but for its version + 1: a re-seed.
    private static Supplier<Resource> realFileAtTheNextVersion() {
        try (var in = new ClassPathResource("seed/srd-species.json").getInputStream()) {
            ObjectNode root = (ObjectNode) MAPPER.readTree(in);
            root.put("version", root.get("version").asInt() + 1);
            byte[] bytes = MAPPER.writeValueAsBytes(root);
            return () -> new ByteArrayResource(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}

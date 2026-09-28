package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.Entry;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.startup.SrdSpellSeedApplier;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// SrdClassFeatureSeedApplier against real, Flyway-migrated Postgres: the
// unique keys on feature children, the one-Subclass-Selection-per-class index
// (features_one_selection_per_class), and a character's spent-uses row on a
// seeded feature.
//
// Shares the plain PostgresMigrationTestBase context (no @Import): builds its
// appliers with `new`, inside @DataJpaTest's per-method transaction.
class SrdClassFeatureSeederTest extends PostgresMigrationTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    private CharacterClassRepository classRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private SeedStateRepository seedStateRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    private static SeedClassFeatureFile realFile() {
        try (var in = new ClassPathResource("seed/srd-class-features.json").getInputStream()) {
            return MAPPER.readValue(in, SeedClassFeatureFile.class);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void seedPrerequisites() {
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        new GlobalClassSeeder(classRepository).onStartup();
        new SubclassSelectionSeeder(classRepository).onStartup();
        new SrdSpellSeedApplier(spellRepository, seedStateRepository).apply();
        flushAndClear();
    }

    private SeedFeatureWriter writer() {
        return new SeedFeatureWriter(skillDefinitionRepository, spellRepository);
    }

    private SrdClassFeatureSeedApplier applier() {
        return new SrdClassFeatureSeedApplier(classRepository, writer(), seedStateRepository);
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

    private CharacterClass globalClass(String key) {
        return classRepository.findBySourceKey(key).orElseThrow();
    }

    private Feature feature(String classKey, String featureKey) {
        return globalClass(classKey).getFeatures().stream()
                .filter(f -> featureKey.equals(f.getSourceKey())).findFirst().orElseThrow();
    }

    private void forceReapply() {
        SeedState state = seedStateRepository.findById(SrdClassFeatureSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);
        flushAndClear();
    }

    // Every seeded row, options and nested Selections included, by source key.
    private Map<String, Long> featureIds() {
        List<Feature> all = new ArrayList<>();
        classRepository.findAll().stream().filter(CharacterClass::isGlobal).forEach(c -> collect(c.getFeatures(), all));
        return all.stream().filter(f -> f.getSourceKey() != null)
                .collect(Collectors.toMap(Feature::getSourceKey, Feature::getId));
    }

    private static void collect(List<Feature> features, List<Feature> into) {
        for (Feature f : features) {
            into.add(f);
            collect(f.getOptions(), into);
        }
    }

    @Test
    void appliesTheRealFileEndToEnd() {
        seedPrerequisites();
        var hitDieBefore = globalClass("barbarian").getHitDie();
        applier().apply();
        flushAndClear();

        SeedClassFeatureFile file = realFile();
        assertThat(seedStateRepository.findById(SrdClassFeatureSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(file.version());
        for (Entry entry : file.entries()) {
            CharacterClass cls = globalClass(entry.classKey());
            assertThat(cls.getFeatures().stream().filter(f -> f.getSourceKey() != null))
                    .as(entry.classKey()).hasSize(entry.features().size());
            // D14: the Subclass Selection is still there, once, untouched.
            assertThat(cls.getFeatures().stream().filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION))
                    .as(entry.classKey()).hasSize(1);
        }
        assertThat(globalClass("barbarian").getHitDie()).isEqualTo(hitDieBefore);

        // The generated ASI: OPTIONS -> option -> nested ABILITY Selection.
        Feature asi = feature("fighter", "fighter.asi-6");
        assertThat(asi.getLevel()).isEqualTo(6);
        assertThat(asi.getSelectionType()).isEqualTo(SelectionType.OPTIONS);
        Feature scores = asi.getOptions().stream().filter(o -> "fighter.asi-6.scores".equals(o.getSourceKey()))
                .findFirst().orElseThrow();
        assertThat(scores.getOptions()).singleElement().satisfies(n -> {
            assertThat(n.getSelectionType()).isEqualTo(SelectionType.ABILITY);
            assertThat(n.getSelectionAbilities()).hasSize(6);
            assertThat(n.getPickCounts()).singleElement().satisfies(r -> assertThat(r.getPicks()).isEqualTo(2));
        });
    }

    // Same-content re-apply: stable ids (D13) for features, options and nested
    // Selections, no unique-key collision on their children, and a
    // character's spent-uses row on a seeded feature keeps its feature.
    @Test
    void reapplyingKeepsIdsStableAndUseStateIntact() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Map<String, Long> idsBefore = featureIds();
        long rage = feature("barbarian", "barbarian.rage").getId();
        long characterId = jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Class Seed Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
        long useStateId = jdbc.queryForObject(
                "INSERT INTO character_use_state (character_id, feature_id, used) VALUES (?, ?, 1) RETURNING id",
                Long.class, characterId, rage);
        forceReapply();

        assertThatCode(() -> applier().apply()).doesNotThrowAnyException();
        flushAndClear();

        assertThat(featureIds()).isEqualTo(idsBefore);
        assertThat(jdbc.queryForObject("SELECT feature_id FROM character_use_state WHERE id = ?", Long.class, useStateId))
                .isEqualTo(rage);
    }

    @Test
    void theSameVersionIsSkipped() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Feature rage = feature("barbarian", "barbarian.rage");
        rage.setName("Rage (edited)");
        entityManager.merge(rage);
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(feature("barbarian", "barbarian.rage").getName()).isEqualTo("Rage (edited)");
    }

    // D12: an unknown class key throws, and the seeder bean's catch lets the
    // application start (the applier's transaction rolls back).
    @Test
    void anUnknownClassKeyThrows() throws IOException {
        seedPrerequisites();
        SeedClassFeatureFile real = realFile();
        SeedClassFeatureFile doctored = new SeedClassFeatureFile(real.version(), real.generatedAt(), real.source(),
                List.of(new Entry("not-a-class", true, real.entries().get(1).features())));
        byte[] bytes = MAPPER.writeValueAsBytes(doctored);
        SrdClassFeatureSeedApplier doctoredApplier = new SrdClassFeatureSeedApplier(classRepository, writer(),
                seedStateRepository, () -> new ByteArrayResource(bytes));

        assertThatThrownBy(doctoredApplier::apply).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not-a-class");
    }

    // A newer version adds a feature to a class that already has seeded ones:
    // its children (here an action) must be written too.
    @Test
    void aNewFeatureInALaterVersionKeepsItsChildren() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        new SrdClassFeatureSeedApplier(classRepository, writer(), seedStateRepository,
                SeedFileWithNewFeature.of("seed/srd-class-features.json", "features", "classKey", "fighter",
                        "fighter.seeder-probe", 20)).apply();
        flushAndClear();

        assertThat(feature("fighter", "fighter.seeder-probe").getActions()).extracting(a -> a.getName())
                .containsExactly(SeedFileWithNewFeature.ACTION_NAME);
    }
}

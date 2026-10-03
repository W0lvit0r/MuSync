package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.Entry;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.startup.SrdSpellSeedApplier;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

// SrdClassFeatureSeedApplier against real, Flyway-migrated Postgres: the
// unique keys on feature children, the one-Subclass-Selection-per-class index
// (features_one_selection_per_class), a character's spent-uses row and picks
// (V37) on seeded features, and the PROFICIENCY choice properties.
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
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();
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

    private long insertCharacter() {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Class Seed Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
    }

    // The real file as a JSON tree with its version shifted by `versionDelta`
    // and `change` applied: an older build (-1) or a re-seed (+1).
    private static Supplier<Resource> realFileWith(int versionDelta, Consumer<ObjectNode> change) {
        try (var in = new ClassPathResource("seed/srd-class-features.json").getInputStream()) {
            ObjectNode root = (ObjectNode) MAPPER.readTree(in);
            root.put("version", root.get("version").asInt() + versionDelta);
            change.accept(root);
            byte[] bytes = MAPPER.writeValueAsBytes(root);
            return () -> new ByteArrayResource(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static ObjectNode seedFeature(ObjectNode root, String classKey, String featureKey) {
        for (JsonNode entry : root.get("entries")) {
            if (!classKey.equals(entry.get("classKey").asText())) continue;
            for (JsonNode f : entry.get("features")) {
                if (featureKey.equals(f.get("sourceKey").asText())) return (ObjectNode) f;
            }
        }
        throw new IllegalArgumentException("no feature " + featureKey);
    }

    private SrdClassFeatureSeedApplier applier(Supplier<Resource> file) {
        return new SrdClassFeatureSeedApplier(classRepository, writer(), seedStateRepository, file);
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
        long characterId = insertCharacter();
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

    // Character creation B1: a class skill choice with its scope, its
    // allowed list (in file order) and its pick count.
    @Test
    void proficiencyChoiceIsSeeded() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        Feature skills = feature("fighter", "fighter.skills");
        assertThat(skills.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(skills.getSelectionType()).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(skills.getProficiencyCategory()).isEqualTo(ProficiencyCategory.SKILL);
        assertThat(skills.getClassScope()).isEqualTo(ClassScope.FIRST_CLASS);
        assertThat(skills.getProficiencyLevel()).isNull();
        assertThat(skills.isRequiresProficiency()).isFalse();
        assertThat(skills.getAllowedValues()).extracting(v -> v.getSkillDefinition().getName())
                .containsExactly("Acrobatics", "Animal Handling", "Athletics", "History", "Insight", "Intimidation",
                        "Perception", "Survival");
        assertThat(skills.getAllowedValues()).allSatisfy(v -> assertThat(v.getProficiencyValue()).isNull());
        assertThat(skills.getPickCounts()).extracting(FeaturePickCount::getLevel, FeaturePickCount::getPicks)
                .containsExactly(tuple(1, 2));
    }

    // Character creation B3a: the spell choice settings reach the feature
    // rows -- a limited use on a top-level choice, at will on a nested one,
    // ritual only on an invocation's nested choice.
    @Test
    void spellChoiceSettingsAreSeeded() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        Feature arcanum = feature("warlock", "warlock.mystic-arcanum-6th");
        assertThat(arcanum.getSpellLevel()).isEqualTo(6);
        assertThat(arcanum.getSpellClass().getSourceKey()).isEqualTo("warlock");
        assertThat(arcanum.getSpellAccess()).isEqualTo(SpellChoiceAccess.LIMITED);
        assertThat(arcanum.getSpellUses()).isEqualTo(1);
        assertThat(arcanum.getSpellRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(arcanum.isRitualOnly()).isFalse();
        assertThat(arcanum.isAttackRollOnly()).isFalse();

        Feature signature = feature("wizard", "wizard.signature-spells");
        assertThat(signature.getSpellAccess()).isEqualTo(SpellChoiceAccess.LIMITED);
        assertThat(signature.getSpellUses()).isEqualTo(1);
        assertThat(signature.getSpellRegainAt()).isEqualTo(RegainAt.SHORT_REST);

        List<Feature> nested = new ArrayList<>();
        collect(globalClass("wizard").getFeatures(), nested);
        collect(globalClass("warlock").getFeatures(), nested);
        Map<String, Feature> byKey = nested.stream().filter(f -> f.getSourceKey() != null)
                .collect(Collectors.toMap(Feature::getSourceKey, f -> f));
        Feature mastered = byKey.get("wizard.spell-mastery.mastered-spells.first");
        assertThat(mastered.getSpellAccess()).isEqualTo(SpellChoiceAccess.AT_WILL);
        assertThat(mastered.getSpellUses()).isNull();
        assertThat(mastered.getSpellRegainAt()).isNull();
        Feature rituals = byKey.get("warlock.eldritch-invocations.book-of-ancient-secrets.rituals");
        assertThat(rituals.isRitualOnly()).isTrue();
        assertThat(rituals.getSpellClass()).isNull();
        assertThat(rituals.getSpellAccess()).isNull();

        // Anything but a SPELLS choice keeps the defaults.
        Feature skills = feature("fighter", "fighter.skills");
        assertThat(skills.isRitualOnly()).isFalse();
        assertThat(skills.isAttackRollOnly()).isFalse();
        assertThat(skills.getSpellAccess()).isNull();
    }

    // Rogue Expertise was a text-only GRANTED feature up to version 3: the
    // version that makes it a choice must update that row, not add one (D13).
    @Test
    void expertiseConvertedInPlaceKeepsItsId() {
        seedPrerequisites();
        applier(realFileWith(-1, root -> {
            ObjectNode expertise = seedFeature(root, "rogue", "rogue.expertise");
            expertise.put("kind", "GRANTED");
            expertise.putNull("selection");
        })).apply();
        flushAndClear();
        Feature granted = feature("rogue", "rogue.expertise");
        assertThat(granted.getKind()).isEqualTo(FeatureKind.GRANTED);
        assertThat(granted.getSelectionType()).isNull();
        long id = granted.getId();
        flushAndClear();

        applier().apply();
        flushAndClear();

        Feature choice = feature("rogue", "rogue.expertise");
        assertThat(choice.getId()).isEqualTo(id);
        assertThat(choice.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(choice.getSelectionType()).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(choice.getProficiencyCategory()).isEqualTo(ProficiencyCategory.SKILL);
        assertThat(choice.getProficiencyLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(choice.isRequiresProficiency()).isTrue();
        assertThat(choice.getClassScope()).isNull();
        assertThat(choice.getAllowedValues()).isEmpty();
        assertThat(choice.getPickCounts()).extracting(FeaturePickCount::getLevel, FeaturePickCount::getPicks)
                .containsExactlyInAnyOrder(tuple(1, 2), tuple(6, 4));
    }

    // character_picks cascades when a feature row is deleted (V37), so a
    // re-seed must keep updating features in place: an option pick and a
    // skill pick are still there, on the same rows, after a newer version.
    @Test
    void picksSurviveAReseed() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Feature style = feature("fighter", "fighter.fighting-style");
        long styleId = style.getId();
        long archeryId = style.getOptions().stream()
                .filter(o -> "fighter.fighting-style.archery".equals(o.getSourceKey())).findFirst().orElseThrow().getId();
        long skillsId = feature("fighter", "fighter.skills").getId();
        long athleticsId = skillDefinitionRepository.findByNameIgnoreCase("Athletics").orElseThrow().getId();
        long characterId = insertCharacter();
        long optionPick = jdbc.queryForObject(
                "INSERT INTO character_picks (character_id, selection_feature_id, option_feature_id) "
                        + "VALUES (?, ?, ?) RETURNING id", Long.class, characterId, styleId, archeryId);
        long skillPick = jdbc.queryForObject(
                "INSERT INTO character_picks (character_id, selection_feature_id, skill_definition_id) "
                        + "VALUES (?, ?, ?) RETURNING id", Long.class, characterId, skillsId, athleticsId);
        flushAndClear();

        applier(realFileWith(1, root -> { })).apply();
        flushAndClear();

        assertThat(jdbc.queryForObject("SELECT selection_feature_id FROM character_picks WHERE id = ?", Long.class, optionPick))
                .isEqualTo(styleId);
        assertThat(jdbc.queryForObject("SELECT option_feature_id FROM character_picks WHERE id = ?", Long.class, optionPick))
                .isEqualTo(archeryId);
        assertThat(jdbc.queryForObject("SELECT selection_feature_id FROM character_picks WHERE id = ?", Long.class, skillPick))
                .isEqualTo(skillsId);
        assertThat(jdbc.queryForObject("SELECT skill_definition_id FROM character_picks WHERE id = ?", Long.class, skillPick))
                .isEqualTo(athleticsId);
        assertThat(feature("fighter", "fighter.fighting-style").getId()).isEqualTo(styleId);
        assertThat(feature("fighter", "fighter.skills").getId()).isEqualTo(skillsId);
    }

    // The allowed list is cleared and re-added on every apply, never appended to.
    @Test
    void reseedReplacesTheAllowedList() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        applier(realFileWith(1, root -> { })).apply();
        flushAndClear();

        Feature skills = feature("fighter", "fighter.skills");
        assertThat(skills.getAllowedValues()).hasSize(8);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM feature_selection_values WHERE feature_id = ?",
                Integer.class, skills.getId())).isEqualTo(8);
    }
}

package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.startup.SrdSpellSeedApplier;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.FeatPrerequisiteType;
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

// SrdFeatSeedApplier against real, Flyway-migrated Postgres: the unique keys,
// the D6 nesting CHECKs on features, and -- the reason this seeder updates in
// place -- character_feat_picks' ON DELETE RESTRICT on the option and
// Selection rows a character's pick points at.
//
// Shares the plain PostgresMigrationTestBase context (no @Import): builds its
// appliers with `new`, inside @DataJpaTest's per-method transaction.
class SrdFeatSeederTest extends PostgresMigrationTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    private FeatRepository featRepository;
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

    private static int realFileVersion() {
        try (var in = new ClassPathResource("seed/srd-feats.json").getInputStream()) {
            return MAPPER.readTree(in).get("version").asInt();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // What production has in place before the feat seeder: skills (-1), the
    // global classes (0; Magic Initiate's spell Selections point at them) and
    // the global spells (3).
    private void seedPrerequisites() {
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        new GlobalClassSeeder(classRepository).onStartup();
        new SrdSpellSeedApplier(spellRepository, seedStateRepository).apply();
    }

    private SrdFeatSeedApplier applier() {
        return new SrdFeatSeedApplier(featRepository, classRepository,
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

    private Feat feat(String key) {
        return featRepository.findBySourceKey(key).orElseThrow();
    }

    private void forceReapply() {
        SeedState state = seedStateRepository.findById(SrdFeatSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);
        flushAndClear();
    }

    private Map<String, Long> allFeatureIds() {
        List<Feature> all = new ArrayList<>();
        featRepository.findByCampaignIdIsNullOrderByIdAsc().forEach(f -> collect(f.getFeatures(), all));
        return all.stream().collect(Collectors.toMap(Feature::getSourceKey, Feature::getId));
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
        applier().apply();
        flushAndClear();

        assertThat(seedStateRepository.findById(SrdFeatSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion());
        assertThat(featRepository.findByCampaignIdIsNullOrderByIdAsc()).hasSize(42);

        // D9 prerequisites, in order.
        assertThat(feat("grappler").getPrerequisites()).singleElement().satisfies(p -> {
            assertThat(p.getType()).isEqualTo(FeatPrerequisiteType.MIN_ABILITY);
            assertThat(p.getValue()).isEqualTo(13);
        });
        assertThat(feat("elemental-adept").isRepeatable()).isTrue();

        // D6/D7: Magic Initiate's six class options each nest SPELLS
        // Selections pointing at a real global class.
        Feature spellList = feat("magic-initiate").getFeatures().get(0);
        assertThat(spellList.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(spellList.getOptions()).hasSize(6);
        Feature wizard = spellList.getOptions().stream()
                .filter(o -> o.getSourceKey().endsWith(".wizard")).findFirst().orElseThrow();
        assertThat(wizard.getKind()).isEqualTo(FeatureKind.OPTION);
        Feature cantrips = wizard.getOptions().stream()
                .filter(s -> s.getSelectionType() == SelectionType.SPELLS && s.getSpellLevel() == 0).findFirst().orElseThrow();
        assertThat(cantrips.getSpellClass().getSourceKey()).isEqualTo("wizard");
        assertThat(cantrips.getSpellClass().getCampaignId()).isNull();
        assertThat(cantrips.getPickCounts()).singleElement().satisfies(r -> {
            assertThat(r.getLevel()).isEqualTo(1);
            assertThat(r.getPicks()).isEqualTo(2);
        });
    }

    // The case this seeder exists to get right: a character has picked
    // Magic Initiate's Wizard option. The pick references the option and the
    // Selection with ON DELETE RESTRICT, so a re-seed that recreated them
    // would fail; this one must update them in place, keep every id, and hit
    // no unique key while replacing pick counts and selection abilities.
    @Test
    void reapplyingKeepsIdsStableAndLeavesCharacterPicksIntact() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Map<String, Long> idsBefore = allFeatureIds();
        Feature spellList = feat("magic-initiate").getFeatures().get(0);
        Feature wizard = spellList.getOptions().stream()
                .filter(o -> o.getSourceKey().endsWith(".wizard")).findFirst().orElseThrow();
        long characterId = jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Feat Seed Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
        long characterFeatId = jdbc.queryForObject(
                "INSERT INTO character_feats (character_id, feat_name, feat_id, position) VALUES (?, 'Magic Initiate', ?, 0) RETURNING id",
                Long.class, characterId, feat("magic-initiate").getId());
        jdbc.update("INSERT INTO character_feat_picks (character_feat_id, selection_feature_id, option_feature_id) VALUES (?, ?, ?)",
                characterFeatId, spellList.getId(), wizard.getId());
        forceReapply();

        assertThatCode(() -> applier().apply()).doesNotThrowAnyException();
        flushAndClear();

        assertThat(allFeatureIds()).isEqualTo(idsBefore);
        assertThat(jdbc.queryForObject("SELECT option_feature_id FROM character_feat_picks WHERE character_feat_id = ?",
                Long.class, characterFeatId)).isEqualTo(wizard.getId());
        Feature reloaded = feat("magic-initiate").getFeatures().get(0);
        assertThat(reloaded.getPickCounts()).hasSize(1);
        assertThat(feat("grappler").getPrerequisites()).hasSize(1);
    }

    @Test
    void theSameVersionIsSkipped() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Feat tough = feat("tough");
        tough.setDescription("edited after seeding");
        featRepository.save(tough);
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(feat("tough").getDescription()).isEqualTo("edited after seeding");
    }

    // Owner ruling F1 (S5 for feats): a homebrew feat with a new global's name
    // is renamed once; its links are untouched and other homebrew is left alone.
    @Test
    void aCollidingHomebrewFeatIsRenamedAndOthersAreUntouched() {
        seedPrerequisites();
        Feat homebrewTough = featRepository.save(new Feat(null, 42L, "Tough"));
        Feat homebrewOther = featRepository.save(new Feat(null, 42L, "Lucky Sock"));
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(featRepository.findById(homebrewTough.getId()).orElseThrow().getName()).isEqualTo("Tough (Homebrew)");
        assertThat(featRepository.findById(homebrewOther.getId()).orElseThrow().getName()).isEqualTo("Lucky Sock");
        assertThat(feat("tough").getName()).isEqualTo("Tough");
        assertThat(feat("tough").getCampaignId()).isNull();
    }

    // A newer version adds a part to an existing feat: its children (here an
    // action) must be written too, not dropped by a merge copy.
    @Test
    void aNewPartOnAnExistingFeatKeepsItsChildren() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        new SrdFeatSeedApplier(featRepository, classRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository), seedStateRepository,
                SeedFileWithNewFeature.of("seed/srd-feats.json", "parts", "sourceKey", "grappler",
                        "grappler.seeder-probe", null)).apply();
        flushAndClear();

        assertThat(feat("grappler").getFeatures()).filteredOn(f -> "grappler.seeder-probe".equals(f.getSourceKey()))
                .singleElement().satisfies(f -> assertThat(f.getActions()).extracting(a -> a.getName())
                        .containsExactly(SeedFileWithNewFeature.ACTION_NAME));
    }
}

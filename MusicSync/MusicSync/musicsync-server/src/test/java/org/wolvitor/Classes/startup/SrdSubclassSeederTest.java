package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.startup.SrdSpellSeedApplier;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

// SrdSubclassSeedApplier against real, Flyway-migrated Postgres: the D6 level
// rule's data, the unique keys on feature children and on subclass-scoped
// budget rows (class_id, subclass_id, class_level), and a character entry's
// ON DELETE RESTRICT link to its subclass.
//
// Shares the plain PostgresMigrationTestBase context (no @Import): builds its
// appliers with `new`, inside @DataJpaTest's per-method transaction.
class SrdSubclassSeederTest extends PostgresMigrationTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    private SubclassRepository subclassRepository;
    @Autowired
    private CharacterClassRepository classRepository;
    @Autowired
    private ClassSpellBudgetRepository budgetRepository;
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
        try (var in = new ClassPathResource("seed/srd-subclasses.json").getInputStream()) {
            return MAPPER.readTree(in).get("version").asInt();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void seedPrerequisites() {
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        new GlobalClassSeeder(classRepository).onStartup();
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();
    }

    private SrdSubclassSeedApplier applier() {
        return new SrdSubclassSeedApplier(subclassRepository, classRepository, budgetRepository,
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

    private Subclass subclass(String key) {
        return subclassRepository.findBySourceKey(key).orElseThrow();
    }

    private CharacterClass globalClass(String key) {
        return classRepository.findBySourceKey(key).orElseThrow();
    }

    private void forceReapply() {
        SeedState state = seedStateRepository.findById(SrdSubclassSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);
        flushAndClear();
    }

    private Map<String, Long> featureIds() {
        List<Feature> all = new ArrayList<>();
        subclassRepository.findByCampaignIdIsNull().forEach(s -> s.getFeatures().forEach(f -> {
            all.add(f);
            all.addAll(f.getOptions());
        }));
        return all.stream().collect(Collectors.toMap(Feature::getSourceKey, Feature::getId));
    }

    @Test
    void appliesTheRealFileEndToEnd() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        assertThat(seedStateRepository.findById(SrdSubclassSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion());
        assertThat(subclassRepository.findByCampaignIdIsNull()).hasSize(44);
        assertThat(subclassRepository.findByParentClass_Id(globalClass("wizard").getId())).hasSize(8);

        Subclass life = subclass("life-domain");
        assertThat(life.getParentClass().getSourceKey()).isEqualTo("cleric");
        assertThat(life.getFeatures()).allSatisfy(f -> assertThat(f.getLevel()).isGreaterThanOrEqualTo(1));
        // Domain spells by tier, always prepared.
        Feature firstTier = life.getFeatures().stream()
                .filter(f -> "life-domain.life-domain-spells-table-1".equals(f.getSourceKey())).findFirst().orElseThrow();
        assertThat(firstTier.getPassives()).flatExtracting(p -> p.getSpellEffects())
                .isNotEmpty()
                .allSatisfy(e -> assertThat(e.getAccessType()).isEqualTo(SpellAccessType.ALWAYS_PREPARED));

        // Third caster (seeding spec D5).
        Subclass ek = subclass("eldritch-knight");
        assertThat(ek.getCasterProgression()).isEqualTo(CasterProgression.THIRD);
        // Derived-sheet-values A9: the third casters cast with INT; others have none.
        assertThat(ek.getSpellcastingAbility()).isEqualTo(Ability.INT);
        assertThat(subclass("arcane-trickster").getSpellcastingAbility()).isEqualTo(Ability.INT);
        assertThat(life.getSpellcastingAbility()).isNull();
        // A7: Bonus Proficiencies grant heavy armor.
        assertThat(life.getFeatures().stream().filter(f -> "life-domain.bonus-proficiency".equals(f.getSourceKey()))
                .findFirst().orElseThrow().getPassives())
                .flatExtracting(p -> p.getProficiencyEffects()).extracting(g -> g.getValue())
                .containsExactly("HEAVY_ARMOR");
        assertThat(budgetRepository.findBySubclass_Id(ek.getId())).hasSize(18)
                .allSatisfy(b -> assertThat(b.getCharacterClass().getSourceKey()).isEqualTo("fighter"));
    }

    // Same-content re-apply: stable ids (D13) for features and options, no
    // unique-key collision on feature children or budget rows, and a
    // character entry linked to a seeded subclass keeps its link.
    @Test
    void reapplyingKeepsIdsStableAndCharacterLinksIntact() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Map<String, Long> idsBefore = featureIds();
        Subclass ek = subclass("eldritch-knight");
        List<Long> budgetIdsBefore = budgetRepository.findBySubclass_Id(ek.getId()).stream()
                .map(ClassSpellBudget::getId).sorted().toList();
        long characterId = jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'Subclass Seed Pip', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
        long entryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name, class_id, subclass_name, subclass_id) "
                        + "VALUES (5, ?, 'Fighter', ?, 'Eldritch Knight', ?) RETURNING id",
                Long.class, characterId, globalClass("fighter").getId(), ek.getId());
        forceReapply();

        assertThatCode(() -> applier().apply()).doesNotThrowAnyException();
        flushAndClear();

        assertThat(featureIds()).isEqualTo(idsBefore);
        assertThat(budgetRepository.findBySubclass_Id(ek.getId()).stream().map(ClassSpellBudget::getId).sorted().toList())
                .isEqualTo(budgetIdsBefore);
        assertThat(jdbc.queryForObject("SELECT subclass_id FROM character_classes WHERE id = ?", Long.class, entryId))
                .isEqualTo(ek.getId());
    }

    @Test
    void theSameVersionIsSkipped() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Subclass champion = subclass("champion");
        champion.setName("Champion (edited)");
        subclassRepository.save(champion);
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(subclass("champion").getName()).isEqualTo("Champion (edited)");
    }

    // Owner ruling F1/S5: a homebrew subclass under the same global class with
    // a new global's name is renamed once; others are untouched.
    @Test
    void aCollidingHomebrewSubclassIsRenamedAndOthersAreUntouched() {
        seedPrerequisites();
        CharacterClass fighter = globalClass("fighter");
        Subclass homebrewChampion = subclassRepository.save(new Subclass(null, fighter, 9L, "Champion"));
        Subclass homebrewOther = subclassRepository.save(new Subclass(null, fighter, 9L, "Rune Knight"));
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(subclassRepository.findById(homebrewChampion.getId()).orElseThrow().getName()).isEqualTo("Champion (Homebrew)");
        assertThat(subclassRepository.findById(homebrewOther.getId()).orElseThrow().getName()).isEqualTo("Rune Knight");
        assertThat(subclass("champion").getCampaignId()).isNull();
    }

    // A newer version adds a feature to an existing subclass: its children
    // (here an action) must be written too, not dropped by a merge copy.
    @Test
    void aNewFeatureOnAnExistingSubclassKeepsItsChildren() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        new SrdSubclassSeedApplier(subclassRepository, classRepository, budgetRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository), seedStateRepository,
                SeedFileWithNewFeature.of("seed/srd-subclasses.json", "features", "sourceKey", "champion",
                        "champion.seeder-probe", 3)).apply();
        flushAndClear();

        assertThat(subclass("champion").getFeatures()).filteredOn(f -> "champion.seeder-probe".equals(f.getSourceKey()))
                .singleElement().satisfies(f -> assertThat(f.getActions()).extracting(a -> a.getName())
                        .containsExactly(SeedFileWithNewFeature.ACTION_NAME));
    }

    // Character creation B3a: the Circle of the Land's bonus cantrip comes
    // from the druid list -- the spell class resolves to the GLOBAL Druid --
    // and is always available (no restriction, no uses).
    @Test
    void spellChoiceSettingsAreSeeded() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        Feature cantrip = subclass("circle-of-the-land").getFeatures().stream()
                .filter(f -> "circle-of-the-land.bonus-cantrip".equals(f.getSourceKey())).findFirst().orElseThrow();
        assertThat(cantrip.getSpellLevel()).isZero();
        assertThat(cantrip.getSpellClass().getSourceKey()).isEqualTo("druid");
        assertThat(cantrip.getSpellClass().getCampaignId()).isNull();
        assertThat(cantrip.isRitualOnly()).isFalse();
        assertThat(cantrip.isAttackRollOnly()).isFalse();
        assertThat(cantrip.getSpellAccess()).isNull();
        assertThat(cantrip.getSpellUses()).isNull();
        assertThat(cantrip.getSpellRegainAt()).isNull();
    }

    // Character creation B3b (plan P1): the third casters cast from the
    // GLOBAL wizard list; a re-apply keeps it, an unknown key fails naming it.
    @Test
    void spellListClassIsApplied() throws IOException {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        Long wizardId = globalClass("wizard").getId();
        assertThat(subclass("eldritch-knight").getSpellListClass().getId()).isEqualTo(wizardId);
        assertThat(subclass("eldritch-knight").getSpellListClass().getCampaignId()).isNull();
        assertThat(subclass("arcane-trickster").getSpellListClass().getId()).isEqualTo(wizardId);
        assertThat(subclass("champion").getSpellListClass()).isNull();

        Map<String, Long> idsBefore = featureIds();
        forceReapply();
        applier().apply();
        flushAndClear();
        assertThat(subclass("eldritch-knight").getSpellListClass().getId()).isEqualTo(wizardId);
        assertThat(subclass("champion").getSpellListClass()).isNull();
        assertThat(featureIds()).isEqualTo(idsBefore);

        ObjectNode root;
        try (var in = new ClassPathResource("seed/srd-subclasses.json").getInputStream()) {
            root = (ObjectNode) MAPPER.readTree(in);
        }
        root.put("version", root.get("version").asInt() + 1);
        for (var e : root.get("entries")) {
            if ("eldritch-knight".equals(e.get("sourceKey").asText())) {
                ((ObjectNode) e).put("spellListClass", "no-such-class");
            }
        }
        byte[] bytes = MAPPER.writeValueAsBytes(root);
        SrdSubclassSeedApplier broken = new SrdSubclassSeedApplier(subclassRepository, classRepository,
                budgetRepository, new SeedFeatureWriter(skillDefinitionRepository, spellRepository),
                seedStateRepository, () -> new ByteArrayResource(bytes));
        assertThatCode(broken::apply).isInstanceOf(IllegalStateException.class).hasMessageContaining("no-such-class");
    }

    // Character creation B1: Blessings of Knowledge grants two of four
    // skills with expertise, and does not need them to be proficient first.
    @Test
    void knowledgeDomainExpertiseIsSeeded() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        Feature blessings = subclass("knowledge-domain").getFeatures().stream()
                .filter(f -> "knowledge-domain.blessings-of-knowledge-skills".equals(f.getSourceKey()))
                .findFirst().orElseThrow();
        assertThat(blessings.getProficiencyLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(blessings.isRequiresProficiency()).isFalse();
        assertThat(blessings.getClassScope()).isNull();
        assertThat(blessings.getAllowedValues()).extracting(v -> v.getSkillDefinition().getName())
                .containsExactly("Arcana", "History", "Nature", "Religion");
        assertThat(blessings.getPickCounts()).singleElement().satisfies(r -> assertThat(r.getPicks()).isEqualTo(2));
    }
}

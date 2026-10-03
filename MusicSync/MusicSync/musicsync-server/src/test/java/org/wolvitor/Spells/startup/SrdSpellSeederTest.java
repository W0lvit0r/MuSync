package org.wolvitor.Spells.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.startup.GlobalClassSeeder;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.services.SpellManagementService;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellDamageDTO;
import org.wolvitor.dtos.Spells.SpellUpcastRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellClassification;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.enums.ValueSource;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

// Testcontainers, real Postgres, not @DataJpaTest-over-H2 -- like
// SubclassBudgetTest, beside which this sits. The reason: the real
// spells/damages/spell_upcast_rows CHECK constraints (enum-name lists) and
// the spell_upcast_rows_spell_id_level_key UNIQUE constraint the
// failure-rollback clause deliberately trips are exactly what a fake
// datasource can't prove.
//
// Every non-failure test below constructs its own SrdSpellSeedApplier with
// `new` (no Spring proxy) -- @Transactional doesn't matter for those: none
// of them need mid-method rollback, and JpaRepository.save() is itself
// transactional-aware regardless of whether the calling object is a
// proxied bean, so each save participates in (or opens its own) real
// transaction either way. Only failureRollback needs the ANNOTATION to
// actually apply -- see its own comment for why that one bean is defined
// as a genuine Spring @Bean instead.
//
// This @Import (CorruptResourceConfig, its own extra @Bean) already gives
// this class a Spring context unique to it, uncached by any other
// Postgres-backed test class -- same shape as FeatTreeFlushTest's own
// @Import set. That context's default HikariCP pool (10 connections) is
// its own share of the shared Testcontainers container's max_connections,
// on top of every other cached context's own pool; under full-suite load
// this is exactly the "too many clients already" failure mode E2 already
// solved elsewhere (FeatTreeFlushTest, SpellbookGrantedSpellsTest,
// CharacterUseStateServiceTest). Capped the same way here.
@Import(SrdSpellSeederTest.CorruptResourceConfig.class)
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class SrdSpellSeederTest extends PostgresMigrationTestBase {

    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private CharacterClassRepository classRepository;
    @Autowired
    private SeedStateRepository seedStateRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private SrdSpellSeedApplier corruptResourceApplier;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TestConfiguration
    static class CorruptResourceConfig {
        @Bean
        SrdSpellSeedApplier corruptResourceApplier(SpellRepository spellRepository,
                                                     CharacterClassRepository classRepository,
                                                     SeedStateRepository seedStateRepository) {
            return new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository,
                    () -> resourceOf(corruptFile()));
        }
    }

    // Only failureRollsBackTheWholeApplyAndDoesNotBumpSeedState below
    // actually depends on this: it opts out of @DataJpaTest's per-method
    // transaction (Propagation.NOT_SUPPORTED, see its own comment) to
    // observe a REAL commit/rollback boundary, making it the one test in
    // this class with no automatic-rollback safety net -- if the seeder's
    // rollback ever regressed, its rows would survive PERMANENTLY in the
    // shared Testcontainers Postgres container across every later test
    // run, not just this one. Every other test stays inside that
    // per-method transaction and is auto-rolled-back regardless of
    // whether this method runs, so for them this is a genuine no-op, not
    // "defensive" cleanup with something to actually guard against. Named
    // after that one test's own fixture spells ("Zzz Valid One", "Zzz
    // Corrupt Two") plus SEED_NAME rather than kept generic on purpose --
    // renaming or replacing that test's fixtures must update this method
    // too.
    @AfterEach
    void cleanUpFailureRollbackArtifacts() {
        spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Valid One").ifPresent(spellRepository::delete);
        spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Corrupt Two").ifPresent(spellRepository::delete);
        seedStateRepository.deleteById(SrdSpellSeedApplier.SEED_NAME);
    }

    private static Resource resourceOf(SeedSpellFile file) {
        try {
            return new ByteArrayResource(MAPPER.writeValueAsBytes(file));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // The committed seed file's own version, read rather than hard-coded:
    // every curation run bumps it (v1 was the pre-curation snapshot parse),
    // and the end-to-end tests only care that the applier records whatever
    // version the real file carries.
    private static int realFileVersion() {
        try (var in = new org.springframework.core.io.ClassPathResource("seed/srd-spells.json").getInputStream()) {
            return MAPPER.readTree(in).get("version").asInt();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private SrdSpellSeedApplier applierFor(SeedSpellFile file) {
        return new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository, () -> resourceOf(file));
    }

    private static SeedSpell minimalSpell(String name, String curationNote, List<SeedDamage> damages,
                                           List<SeedUpcastRow> upcastRows) {
        return new SeedSpell(name, 1, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null,
                true, false, false, null,
                false, false, 0, DurationUnit.INSTANTANEOUS,
                "a minimal test spell", null, false,
                null, 1, damages, upcastRows,
                "test-source-key", List.of(), curationNote);
    }

    // minimalSpell with a class list (global class keys).
    private static SeedSpell classedSpell(String name, String... classKeys) {
        return new SeedSpell(name, 1, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null,
                true, false, false, null,
                false, false, 0, DurationUnit.INSTANTANEOUS,
                "a minimal test spell", null, false,
                null, 1, List.of(), List.of(),
                "test-source-key", List.of(classKeys), "pre-curation");
    }

    // What production has in place before the spell seeder (order 3) runs:
    // the global classes (GlobalClassSeeder, order 0).
    private void seedGlobalClasses() {
        new GlobalClassSeeder(classRepository).onStartup();
    }

    private CharacterClass globalClass(String key) {
        return classRepository.findBySourceKey(key).filter(CharacterClass::isGlobal).orElseThrow();
    }

    // The class keys class_spells really holds for a spell, read past the
    // persistence context.
    private List<String> storedClassKeys(Long spellId) {
        entityManager.flush();
        return jdbc.queryForList("""
                SELECT c.source_key FROM class_spells cs JOIN classes c ON c.id = cs.class_id
                WHERE cs.spell_id = ? ORDER BY c.source_key""", String.class, spellId);
    }

    // The seed entry every "update in place" / "insert" test compares
    // against: every scalar field distinct from minimalSpell's, one
    // damage row, one upcast row -- so a field/collection left untouched
    // by the applier is caught.
    private static SeedSpell richSpell(String name) {
        return new SeedSpell(name, 3, SpellSchool.NECROMANCY, CastingTime.MINUTE, 10,
                RangeType.SIGHT, 120, AreaOfEffectShape.SPHERE, 20, null,
                false, true, true, "a bit of bone",
                true, true, 8, DurationUnit.HOUR,
                "a rich test spell", "even richer at higher levels", true,
                Ability.WIS, 2,
                List.of(new SeedDamage(DamageDie.D8, 2, null, DamageTypes.NECROTIC,
                        ValueSource.FLAT, null, 1)),
                List.of(new SeedUpcastRow(4, 1, DamageDie.D8, null, null, null, null, null, null, null)),
                "test-source-key", List.of(), "curated");
    }

    private static SeedSpellFile fileOf(int version, SeedSpell... spells) {
        return new SeedSpellFile(version, "test-generated-at", "test-source", List.of(spells));
    }

    private static SeedSpellFile corruptFile() {
        // "Zzz Valid One" has no upcast rows and would be committed first;
        // "Zzz Corrupt Two" carries two upcast rows at the SAME level,
        // which spell_upcast_rows_spell_id_level_key (a real UNIQUE
        // constraint, not a Java-side check) rejects on the second
        // insert -- a genuine, naturally-occurring corrupt-seed failure,
        // not a special test-only hook. Both spells are inserted with
        // IDENTITY-generated ids, so the first spell's INSERT (and its
        // corrupt sibling's first upcast row) really lands in Postgres
        // before the second upcast row's insert throws -- there is real
        // partial work for the rollback to undo.
        SeedSpell valid = minimalSpell("Zzz Valid One", "pre-curation", List.of(), List.of());
        SeedSpell corrupt = minimalSpell("Zzz Corrupt Two", "pre-curation", List.of(),
                List.of(new SeedUpcastRow(3, 1, DamageDie.D6, null, null, null, null, null, null, null),
                        new SeedUpcastRow(3, 2, DamageDie.D8, null, null, null, null, null, null, null)));
        return fileOf(1, valid, corrupt);
    }

    // --- end-to-end against the real committed file --------------------------

    // Uses the default constructor (real classpath seed/srd-spells.json,
    // 319 spells -- SrdSpellSeedFileTest's own count) instead of a
    // doctored resource: a full, realistic run start to finish. Every
    // other test below uses a small doctored file so the suite stays
    // fast (this one alone takes a couple of seconds).
    @Test
    void appliesTheRealCommittedSeedFileEndToEnd() {
        seedGlobalClasses();
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();

        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion());
        List<Spell> globals = spellRepository.findByCampaignIdIsNull();
        assertThat(globals).hasSize(319);
        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("magic missile")).isPresent();
    }

    // --- insert -------------------------------------------------------------

    @Test
    void insertsASpellAbsentFromTheDatabase() {
        applierFor(fileOf(1, richSpell("Fresh Global Spell"))).apply();

        Spell saved = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fresh Global Spell").orElseThrow();
        assertThat(saved.getLevel()).isEqualTo(3);
        assertThat(saved.getSchool()).isEqualTo(SpellSchool.NECROMANCY);
        assertThat(saved.getCastingTime()).isEqualTo(CastingTime.MINUTE);
        assertThat(saved.getCastingTimeAmount()).isEqualTo(10);
        assertThat(saved.getRangeType()).isEqualTo(RangeType.SIGHT);
        assertThat(saved.getRangeFeet()).isEqualTo(120);
        assertThat(saved.getAreaOfEffectShape()).isEqualTo(AreaOfEffectShape.SPHERE);
        assertThat(saved.getAreaOfEffectSize()).isEqualTo(20);
        assertThat(saved.isVerbalComponent()).isFalse();
        assertThat(saved.isSomaticComponent()).isTrue();
        assertThat(saved.isMaterialComponent()).isTrue();
        assertThat(saved.getMaterialDescription()).isEqualTo("a bit of bone");
        assertThat(saved.isConcentration()).isTrue();
        assertThat(saved.isRitual()).isTrue();
        assertThat(saved.getDuration()).isEqualTo(8);
        assertThat(saved.getDurationUnit()).isEqualTo(DurationUnit.HOUR);
        assertThat(saved.getDescription()).isEqualTo("a rich test spell");
        assertThat(saved.getHigherLevelDescription()).isEqualTo("even richer at higher levels");
        assertThat(saved.isAttackRoll()).isTrue();
        assertThat(saved.getSaveAbility()).isEqualTo(Ability.WIS);
        assertThat(saved.getTargetCount()).isEqualTo(2);

        assertThat(saved.getDamages()).singleElement().satisfies(d -> {
            assertThat(d.getDie()).isEqualTo(DamageDie.D8);
            assertThat(d.getAmount()).isEqualTo(2);
            assertThat(d.getDamageType()).isEqualTo(DamageTypes.NECROTIC);
            assertThat(d.getValueSource()).isEqualTo(ValueSource.FLAT);
            assertThat(d.getCastQuantity()).isEqualTo(1);
        });
        assertThat(saved.getUpcastRows()).singleElement().satisfies(row -> {
            assertThat(row.getLevel()).isEqualTo(4);
            assertThat(row.getDieAmount()).isEqualTo(1);
            assertThat(row.getDieType()).isEqualTo(DamageDie.D8);
        });
    }

    // --- round trip through the real read path --------------------------------

    // Seeds one representative spell (damages + upcast rows both present,
    // via richSpell) through the REAL SrdSpellSeedApplier path, then reads
    // it back through SpellManagementService.toDto -- the same static
    // mapper the controller's GET endpoints use -- and compares every field
    // against the seed model's own values. This is the closest thing left
    // to an import round-trip test now that POST /api/spells/import is
    // retired: it proves the seeder's write side and the read side agree
    // on every scalar, every damage row and every upcast row.
    @Test
    void seededSpellRoundTripsThroughToDtoFieldByField() {
        SeedSpell seed = richSpell("Round Trip Spell");
        applierFor(fileOf(1, seed)).apply();

        Spell saved = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Round Trip Spell").orElseThrow();
        SpellDTO dto = SpellManagementService.toDto(saved);

        assertThat(dto.getName()).isEqualTo(seed.name());
        assertThat(dto.getLevel()).isEqualTo(seed.level());
        assertThat(dto.getSchool()).isEqualTo(seed.school());
        assertThat(dto.getCastingTime()).isEqualTo(seed.castingTime());
        assertThat(dto.getCastingTimeAmount()).isEqualTo(seed.castingTimeAmount());
        assertThat(dto.getRangeType()).isEqualTo(seed.rangeType());
        assertThat(dto.getRangeFeet()).isEqualTo(seed.rangeFeet());
        assertThat(dto.getAreaOfEffectShape()).isEqualTo(seed.areaOfEffectShape());
        assertThat(dto.getAreaOfEffectSize()).isEqualTo(seed.areaOfEffectSize());
        assertThat(dto.getAreaOfEffectSize2()).isEqualTo(seed.areaOfEffectSize2());
        assertThat(dto.isVerbalComponent()).isEqualTo(seed.verbalComponent());
        assertThat(dto.isSomaticComponent()).isEqualTo(seed.somaticComponent());
        assertThat(dto.isMaterialComponent()).isEqualTo(seed.materialComponent());
        assertThat(dto.getMaterialDescription()).isEqualTo(seed.materialDescription());
        assertThat(dto.isConcentration()).isEqualTo(seed.concentration());
        assertThat(dto.isRitual()).isEqualTo(seed.ritual());
        assertThat(dto.getDuration()).isEqualTo(seed.duration());
        assertThat(dto.getDurationUnit()).isEqualTo(seed.durationUnit());
        assertThat(dto.getDescription()).isEqualTo(seed.description());
        assertThat(dto.getHigherLevelDescription()).isEqualTo(seed.higherLevelDescription());
        assertThat(dto.isAttackRoll()).isEqualTo(seed.attackRoll());
        assertThat(dto.getSaveAbility()).isEqualTo(seed.saveAbility());
        assertThat(dto.getTargetCount()).isEqualTo(seed.targetCount());
        // Derived, not seeded -- attackRoll=true + saveAbility=WIS on
        // richSpell means both mechanics are present at once.
        assertThat(dto.getClassification()).isEqualTo(SpellClassification.BOTH);

        assertThat(dto.getDamages()).hasSameSizeAs(seed.damages());
        SeedDamage seedDamage = seed.damages().get(0);
        SpellDamageDTO damageDto = dto.getDamages().get(0);
        assertThat(damageDto.getDie()).isEqualTo(seedDamage.die());
        assertThat(damageDto.getAmount()).isEqualTo(seedDamage.amount());
        assertThat(damageDto.getBaseDamage()).isEqualTo(seedDamage.baseDamage());
        assertThat(damageDto.getDamageType()).isEqualTo(seedDamage.damageType());
        assertThat(damageDto.getValueSource()).isEqualTo(seedDamage.valueSource());
        assertThat(damageDto.getAbilityRef()).isEqualTo(seedDamage.abilityRef());
        assertThat(damageDto.getCastQuantity()).isEqualTo(seedDamage.castQuantity());

        assertThat(dto.getUpcastRows()).hasSameSizeAs(seed.upcastRows());
        SeedUpcastRow seedRow = seed.upcastRows().get(0);
        SpellUpcastRowDTO rowDto = dto.getUpcastRows().get(0);
        assertThat(rowDto.getLevel()).isEqualTo(seedRow.level());
        assertThat(rowDto.getDieAmount()).isEqualTo(seedRow.dieAmount());
        assertThat(rowDto.getDieType()).isEqualTo(seedRow.dieType());
        assertThat(rowDto.getFlatDamage()).isEqualTo(seedRow.flatDamage());
        assertThat(rowDto.getQuantityOfCasts()).isEqualTo(seedRow.quantityOfCasts());
        assertThat(rowDto.getTargetCount()).isEqualTo(seedRow.targetCount());
        assertThat(rowDto.getDuration()).isEqualTo(seedRow.duration());
        assertThat(rowDto.getDurationUnit()).isEqualTo(seedRow.durationUnit());
        assertThat(rowDto.getAreaSize()).isEqualTo(seedRow.areaSize());
        assertThat(rowDto.getConcentration()).isEqualTo(seedRow.concentration());
    }

    // --- update in place, with orphan replacement ----------------------------

    @Test
    void updatesAStoredGlobalInPlaceReplacingDamagesAndUpcastRows() {
        // Seed once with the minimal shape (one damage, no upcast row) so
        // there is something concrete for the second apply to replace.
        SeedSpell original = minimalSpell("Update Target", "pre-curation",
                List.of(new SeedDamage(DamageDie.D4, 1, null, DamageTypes.FIRE, ValueSource.FLAT, null, 1)),
                List.of());
        applierFor(fileOf(1, original)).apply();
        Spell before = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Update Target").orElseThrow();
        Long stableId = before.getId();
        Long oldDamageId = before.getDamages().get(0).getId();

        // A different version's file re-seeds the SAME name (different
        // case, proving the case-insensitive match) with every scalar
        // field changed and a completely different damage/upcast shape.
        applierFor(fileOf(2, richSpell("UPDATE TARGET"))).apply();

        Spell after = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("update target").orElseThrow();
        assertThat(after.getId()).isEqualTo(stableId);
        assertThat(after.getName()).isEqualTo("UPDATE TARGET");
        assertThat(after.getLevel()).isEqualTo(3);
        assertThat(after.getSchool()).isEqualTo(SpellSchool.NECROMANCY);
        assertThat(after.getDurationUnit()).isEqualTo(DurationUnit.HOUR);

        assertThat(after.getDamages()).singleElement().satisfies(d -> {
            assertThat(d.getId()).isNotEqualTo(oldDamageId);
            assertThat(d.getDie()).isEqualTo(DamageDie.D8);
            assertThat(d.getDamageType()).isEqualTo(DamageTypes.NECROTIC);
        });
        assertThat(after.getUpcastRows()).singleElement()
                .satisfies(row -> assertThat(row.getLevel()).isEqualTo(4));

        // The old damage row is genuinely gone (orphanRemoval), not just
        // unlinked from the spell.
        assertThat(after.getDamages()).extracting("id").doesNotContain(oldDamageId);
    }

    // --- idempotence ----------------------------------------------------------

    @Test
    void secondRunAtTheSameVersionDoesNothing() {
        SeedSpellFile file = fileOf(1, minimalSpell("Idempotent Spell", "pre-curation", List.of(), List.of()));
        applierFor(file).apply();
        Spell seeded = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Idempotent Spell").orElseThrow();
        Long stableId = seeded.getId();

        // A sentinel manual edit -- if the second run re-applies the seed,
        // this gets clobbered back to "a minimal test spell".
        seeded.setDescription("DM's own house-ruled wording");
        spellRepository.save(seeded);

        applierFor(file).apply();

        Spell afterSecondRun = spellRepository.findById(stableId).orElseThrow();
        assertThat(afterSecondRun.getDescription()).isEqualTo("DM's own house-ruled wording");
        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(1);
    }

    // --- downgrade protection ------------------------------------------------

    // A stale/rolled-back seed file deployed after a newer one already
    // applied must never move seed_state backward or re-apply older
    // content -- this is the pattern every later E3-E6 content seeder
    // copies, so it has to hold even when seed_state is AHEAD of the file
    // (not just equal to it, which secondRunAtTheSameVersionDoesNothing
    // already covers).
    @Test
    void seedStateAheadOfTheFileVersionIsNeverMovedBackward() {
        // A spell already seeded by some later version, then hand-edited --
        // exactly what the sentinel proves in secondRunAtTheSameVersionDoesNothing,
        // but here seed_state is AHEAD of the file being (re-)applied, not
        // equal to it.
        applierFor(fileOf(1, minimalSpell("Downgrade Spell", "pre-curation", List.of(), List.of()))).apply();
        Spell seeded = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Downgrade Spell").orElseThrow();
        Long stableId = seeded.getId();
        seeded.setDescription("DM's own house-ruled wording");
        spellRepository.save(seeded);
        SeedState state = seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(99);
        seedStateRepository.save(state);

        // A stale/rolled-back file at version 1 -- older than the recorded
        // 99 -- tries to reapply and would clobber the sentinel if allowed.
        SeedSpellFile staleFile = fileOf(1,
                minimalSpell("Downgrade Spell", "curated: rolled back by mistake", List.of(), List.of()));
        applierFor(staleFile).apply();

        Spell afterStaleRun = spellRepository.findById(stableId).orElseThrow();
        assertThat(afterStaleRun.getDescription()).isEqualTo("DM's own house-ruled wording");
        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(99);
    }

    // --- forced version-0 re-apply ---------------------------------------------

    @Test
    void forcingSeedStateBackToVersionZeroReappliesAndRecordsTheRealVersion() {
        SeedSpell first = minimalSpell("Reapply Spell", "pre-curation", List.of(), List.of());
        applierFor(fileOf(1, first)).apply();
        SeedState state = seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);

        SeedSpell changed = minimalSpell("Reapply Spell", "curated: fixed wording", List.of(), List.of());
        applierFor(fileOf(1, changed)).apply();

        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(1);
    }

    // --- never deletes -----------------------------------------------------

    @Test
    void neverDeletesAGlobalSpellAbsentFromTheSeed() {
        applierFor(fileOf(1, minimalSpell("Survivor Global", "pre-curation", List.of(), List.of()))).apply();
        Long survivorId = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Survivor Global")
                .orElseThrow().getId();

        // Version 2's file no longer mentions "Survivor Global" at all.
        applierFor(fileOf(2, minimalSpell("A Different Spell", "pre-curation", List.of(), List.of()))).apply();

        assertThat(spellRepository.findById(survivorId)).isPresent();
        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Survivor Global")).isPresent();
    }

    // --- homebrew untouched --------------------------------------------------

    @Test
    void aCampaignSpellSharingASeedSpellsNameIsNotModified() {
        Spell homebrew = new Spell();
        homebrew.setCampaignId(42L);
        homebrew.setName("Shared Name Spell");
        homebrew.setLevel(9);
        homebrew.setDescription("this DM's own homebrew version");
        homebrew.setDurationUnit(DurationUnit.INSTANTANEOUS);
        Spell savedHomebrew = spellRepository.save(homebrew);

        applierFor(fileOf(1, richSpell("Shared Name Spell"))).apply();

        Spell homebrewAfter = spellRepository.findById(savedHomebrew.getId()).orElseThrow();
        assertThat(homebrewAfter.getLevel()).isEqualTo(9);
        assertThat(homebrewAfter.getDescription()).isEqualTo("this DM's own homebrew version");

        Spell global = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Shared Name Spell").orElseThrow();
        assertThat(global.getId()).isNotEqualTo(savedHomebrew.getId());
        assertThat(global.getLevel()).isEqualTo(3);
    }

    // --- class lists ----------------------------------------------------------

    // The real file: Fire Bolt is a Sorcerer and Wizard spell.
    @Test
    void classListsAreSeeded() {
        seedGlobalClasses();
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();
        Long fireBoltId = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fire Bolt").orElseThrow().getId();
        assertThat(storedClassKeys(fireBoltId)).containsExactly("sorcerer", "wizard");

        entityManager.clear();
        Spell fireBolt = spellRepository.findById(fireBoltId).orElseThrow();
        assertThat(fireBolt.getCastingClasses())
                .containsExactlyInAnyOrder(globalClass("sorcerer"), globalClass("wizard"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM class_spells", Integer.class))
                .isEqualTo(expectedLinkCount());
    }

    // One class_spells row per (class, spell) pair the real file names.
    private static int expectedLinkCount() {
        try (var in = new org.springframework.core.io.ClassPathResource("seed/srd-spells.json").getInputStream()) {
            int links = 0;
            for (var spell : MAPPER.readTree(in).get("spells")) links += spell.get("classes").size();
            return links;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // A re-seed REPLACES a spell's links: one removed by hand comes back, one
    // added by hand goes, and a link the seed keeps is not duplicated.
    @Test
    void reseedReplacesTheLinks() {
        seedGlobalClasses();
        applierFor(fileOf(1, classedSpell("Zzz Classed Spell", "sorcerer", "wizard"))).apply();
        Spell spell = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Classed Spell").orElseThrow();
        Long spellId = spell.getId();
        assertThat(storedClassKeys(spellId)).containsExactly("sorcerer", "wizard");

        spell.getCastingClasses().remove(globalClass("wizard"));
        spell.getCastingClasses().add(globalClass("bard"));
        spellRepository.saveAndFlush(spell);
        assertThat(storedClassKeys(spellId)).containsExactly("bard", "sorcerer");

        applierFor(fileOf(2, classedSpell("Zzz Classed Spell", "sorcerer", "wizard"))).apply();

        assertThat(storedClassKeys(spellId)).containsExactly("sorcerer", "wizard");
    }

    @Test
    void aSpellWithoutClassesLosesItsLinksOnReseed() {
        seedGlobalClasses();
        applierFor(fileOf(1, classedSpell("Zzz Classed Spell", "cleric"))).apply();
        Long spellId = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Classed Spell")
                .orElseThrow().getId();

        applierFor(fileOf(2, classedSpell("Zzz Classed Spell"))).apply();

        assertThat(storedClassKeys(spellId)).isEmpty();
    }

    @Test
    void homebrewSpellsHaveNoSeededClasses() {
        seedGlobalClasses();
        Spell homebrew = new Spell();
        homebrew.setCampaignId(42L);
        homebrew.setName("Zzz Classed Spell");
        homebrew.setLevel(1);
        homebrew.setDurationUnit(DurationUnit.INSTANTANEOUS);
        Long homebrewId = spellRepository.save(homebrew).getId();

        applierFor(fileOf(1, classedSpell("Zzz Classed Spell", "sorcerer", "wizard"))).apply();

        assertThat(storedClassKeys(homebrewId)).isEmpty();
        Long globalId = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Classed Spell")
                .orElseThrow().getId();
        assertThat(storedClassKeys(globalId)).containsExactly("sorcerer", "wizard");
    }

    // An unknown class key is a broken seed file, never a silently skipped
    // link: the apply fails naming the key.
    @Test
    void anUnknownClassKeyFailsTheApplyNamingTheKey() {
        seedGlobalClasses();

        assertThatThrownBy(() -> applierFor(fileOf(1, classedSpell("Zzz Classed Spell", "wizard", "necromancer")))
                .apply())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("necromancer");
    }

    // Only GLOBAL classes are resolved: a campaign's class is never linked,
    // even if it carries the key.
    @Test
    void aClassKeyIsNeverResolvedToAHomebrewClass() {
        seedGlobalClasses();
        CharacterClass homebrew = new CharacterClass(null, 42L, "Zzz Homebrew Class", new ArrayList<>());
        homebrew.setSourceKey("zzz-homebrew");
        classRepository.saveAndFlush(homebrew);

        assertThatThrownBy(() -> applierFor(fileOf(1, classedSpell("Zzz Classed Spell", "zzz-homebrew"))).apply())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("zzz-homebrew");
    }

    // --- same-level upcast re-seed (C1) ---------------------------------------

    // EMPIRICALLY REPRODUCED: within a single flush, Hibernate schedules the
    // NEW child rows' INSERTs before the orphan-removal DELETEs for the rows
    // clear() marked for removal. A clear()+add done inside the SAME flush
    // therefore tries to INSERT a row at a level that the (not-yet-deleted)
    // old row still occupies, tripping spell_upcast_rows_spell_id_level_key
    // -- and this is the ORDINARY case for any curated re-seed that doesn't
    // happen to move every single upcast row to a new level. Left unfixed,
    // this breaks every v2+ apply (and possibly the very first prod deploy,
    // since a stale/duplicate seed_state row could trigger a second apply
    // before curation ever changes a level).
    @Test
    void reseedingKeepsAnUpcastRowAtTheSameLevelWithoutViolatingItsUniqueConstraint() {
        SeedSpell v1 = minimalSpell("Zzz Same Level Spell", "pre-curation", List.of(),
                List.of(new SeedUpcastRow(2, 2, DamageDie.D6, null, null, null, null, null, null, null)));
        applierFor(fileOf(1, v1)).apply();
        Long stableId = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Same Level Spell")
                .orElseThrow().getId();

        // v2 keeps the SAME upcast level (2) but changes its die amount --
        // exactly the shape an ordinary curation pass produces.
        SeedSpell v2 = minimalSpell("Zzz Same Level Spell", "curated", List.of(),
                List.of(new SeedUpcastRow(2, 3, DamageDie.D6, null, null, null, null, null, null, null)));
        assertThatCode(() -> applierFor(fileOf(2, v2)).apply()).doesNotThrowAnyException();

        Spell after = spellRepository.findById(stableId).orElseThrow();
        assertThat(after.getUpcastRows()).singleElement().satisfies(row -> {
            assertThat(row.getLevel()).isEqualTo(2);
            assertThat(row.getDieAmount()).isEqualTo(3);
        });
    }

    // The prod-deploy rewrite scenario: a forced re-apply of the REAL,
    // committed 319-spell file (not a doctored minimal one) must succeed and
    // leave every spell's id unchanged -- proving the fix holds at the real
    // file's actual scale and shape (many spells share upcast levels across
    // versions), not just for one hand-picked spell.
    @Test
    void forcingSeedStateBackToZeroAndReapplyingTheRealFileSucceedsWithStableIds() {
        seedGlobalClasses();
        new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply();
        List<Spell> before = spellRepository.findByCampaignIdIsNull();
        assertThat(before).hasSize(319);
        List<Long> idsBefore = before.stream().map(Spell::getId).sorted().toList();

        SeedState state = seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);

        assertThatCode(() -> new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository).apply())
                .doesNotThrowAnyException();

        List<Spell> after = spellRepository.findByCampaignIdIsNull();
        assertThat(after).hasSize(319);
        assertThat(after.stream().map(Spell::getId).sorted().toList()).isEqualTo(idsBefore);
        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion());
    }

    // --- failure rollback -----------------------------------------------------

    // NOT_SUPPORTED: like SeedStateMigrationTest, this test needs to see a
    // REAL commit/rollback boundary from inside the test method itself --
    // @DataJpaTest's own per-test transaction would just mark itself
    // rollback-only and let Hibernate's auto-flush-before-query still
    // write the partial rows to the (uncommitted) connection, which this
    // test's own assertions would then see as present. Opting out and
    // using the corruptResourceApplier @Bean (a REAL Spring-proxied
    // @Transactional bean, unlike every other test's `new`-constructed
    // instance) means apply()'s transaction is a genuine, independent one
    // that really rolls back before this method's assertions run.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failureRollsBackTheWholeApplyAndDoesNotBumpSeedState() {
        assertThatCode(() -> corruptResourceApplier.apply())
                .isInstanceOf(RuntimeException.class);

        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Valid One")).isEmpty();
        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Corrupt Two")).isEmpty();
        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME)).isEmpty();
    }

    // --- strict deserialization (I2) -------------------------------------------

    // A doctored resource missing a primitive field: Jackson's default
    // record deserialization would otherwise silently default the missing
    // `level` to 0 instead of failing, seeding a wrong-but-valid-looking
    // spell. With FAIL_ON_MISSING_CREATOR_PROPERTIES enabled, readFile()
    // throws before a single spell is even looked up -- there's nothing to
    // roll back at the DB level (unlike failureRollsBackTheWholeApplyAndDoesNotBumpSeedState
    // above, whose failure happens mid-transaction, after real partial
    // writes, and so needs a genuine commit/rollback boundary), so the
    // normal per-test transaction is enough here.
    @Test
    void aResourceMissingAPrimitiveFieldFailsToDeserializeAndNeverTouchesTheDatabase() throws IOException {
        SeedSpellFile validFile = fileOf(1,
                minimalSpell("Zzz Missing Level Spell", "pre-curation", List.of(), List.of()));
        ObjectMapper plainMapper = new ObjectMapper();
        ObjectNode root = (ObjectNode) plainMapper.valueToTree(validFile);
        ((ObjectNode) root.get("spells").get(0)).remove("level");
        Resource doctored = new ByteArrayResource(plainMapper.writeValueAsBytes(root));
        SrdSpellSeedApplier doctoredApplier = new SrdSpellSeedApplier(spellRepository, classRepository, seedStateRepository,
                () -> doctored);

        assertThatCode(doctoredApplier::apply).isInstanceOf(RuntimeException.class);

        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Zzz Missing Level Spell")).isEmpty();
        assertThat(seedStateRepository.findById(SrdSpellSeedApplier.SEED_NAME)).isEmpty();
    }

    // The listener half of the contract -- "does not throw out of the
    // listener" -- is a plain Mockito test, no Postgres/Spring context
    // needed: a mocked applier that throws proves SrdSpellSeeder.onStartup
    // swallows it.
    @Test
    void listenerCatchesAndDoesNotRethrowWhenTheApplierFails() {
        SrdSpellSeedApplier failingApplier = Mockito.mock(SrdSpellSeedApplier.class);
        doThrow(new RuntimeException("doctored failure")).when(failingApplier).apply();
        SrdSpellSeeder seeder = new SrdSpellSeeder(failingApplier);

        assertThatCode(seeder::onStartup).doesNotThrowAnyException();

        verify(failingApplier).apply();
    }

    @Test
    void listenerDelegatesToTheApplierOnSuccess() {
        SrdSpellSeedApplier applier = Mockito.mock(SrdSpellSeedApplier.class);
        SrdSpellSeeder seeder = new SrdSpellSeeder(applier);

        seeder.onStartup();

        verify(applier).apply();
    }
}

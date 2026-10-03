package org.wolvitor.Spells.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

// The transactional collaborator SrdSpellSeeder delegates into. The
// design's "one transaction; on any error rolls back, logs at ERROR, and
// the app still starts" needs the rollback and the catch-and-continue to
// live on DIFFERENT beans: a method calling itself (this class calling its
// own @Transactional method) never goes through the Spring AOP proxy, so
// the transaction advice -- and with it the rollback -- would silently not
// apply. SrdSpellSeeder (no @Transactional) catches; this bean (no
// @EventListener) is the one Spring actually proxies for @Transactional.
//
// Seed name "srd-spells" (SeedState, Task 1 / umbrella spec D12). Matches
// globals by name case-insensitively (SpellRepository
// .findByCampaignIdIsNullAndNameIgnoreCase, Task 3's given interface):
// absent -> insert every field/damage/upcastRow; present -> update every
// scalar field and REPLACE damages/upcastRows in place via the managed
// collections' clear() + FLUSH + add (cascade ALL + orphanRemoval on both,
// so the old rows are genuinely deleted, not just unlinked -- the flush
// between clear() and add() is load-bearing: see upsert()'s own comment
// for the (spell_id, level) UNIQUE-constraint incident, C1, that a plain
// clear()+add in the same flush caused). Never deletes a
// spell, global or campaign-owned; a global spell absent from the seed is
// left untouched and logged at WARN. A campaign (homebrew) spell sharing a
// seed spell's name is never even looked up -- the match is scoped to
// campaignId IS NULL from the start.
//
// Class lists (seed v3): each spell's `classes` are GLOBAL class source keys
// (GlobalClassSeeder, order 0, runs before SrdSpellSeeder's order 3). The
// spell's castingClasses set is REPLACED with exactly those classes on every
// apply -- the seeded links are the seed's, a DM's own lists live elsewhere.
// A key that is not a global class throws and rolls the whole apply back.
@Component
@Slf4j
public class SrdSpellSeedApplier {

    static final String SEED_NAME = "srd-spells";
    private static final String DEFAULT_RESOURCE_PATH = "seed/srd-spells.json";

    private final SpellRepository spellRepository;
    private final CharacterClassRepository classRepository;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    // Strict deserialization (I2): a doctored/corrupt seed file that's
    // missing a primitive field (FAIL_ON_MISSING_CREATOR_PROPERTIES) or
    // carries an explicit null for one (FAIL_ON_NULL_FOR_PRIMITIVES) fails
    // loudly here instead of Jackson silently defaulting a record's int/
    // boolean component to 0/false -- a wrong-but-valid-looking Spell that
    // would otherwise seed silently. Caught by readFile() below, which
    // wraps it the same way an IOException already is, so it still hits
    // the seeder's one-transaction rollback + ERROR-log-without-blocking-
    // startup contract.
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    @Autowired
    public SrdSpellSeedApplier(SpellRepository spellRepository, CharacterClassRepository classRepository,
                                SeedStateRepository seedStateRepository) {
        this(spellRepository, classRepository, seedStateRepository,
                () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook (design Part 2): the seed resource is injectable so tests
    // can point the applier at a small doctored file -- including an
    // intentionally corrupt one for the failure-rollback clause -- instead
    // of always reading the real 319-spell committed file.
    public SrdSpellSeedApplier(SpellRepository spellRepository, CharacterClassRepository classRepository,
                                SeedStateRepository seedStateRepository, Supplier<Resource> resourceSupplier) {
        this.spellRepository = spellRepository;
        this.classRepository = classRepository;
        this.seedStateRepository = seedStateRepository;
        this.resourceSupplier = resourceSupplier;
    }

    @Transactional
    public void apply() {
        SeedSpellFile file = readFile();
        SeedState state = seedStateRepository.findById(SEED_NAME).orElse(null);
        if (state != null && state.getVersion() > file.version()) {
            log.warn("SRD spell seed file version {} is older than the applied version {} -- skipping.",
                    file.version(), state.getVersion());
            return;
        }
        if (state != null && state.getVersion() == file.version()) {
            log.info("SRD spell seed already at version {}; skipping.", file.version());
            return;
        }

        Set<String> seedNames = new HashSet<>();
        // Each class key is looked up once per apply, not once per spell.
        Map<String, CharacterClass> classesByKey = new HashMap<>();
        for (SeedSpell seed : file.spells()) {
            seedNames.add(seed.name().toLowerCase(Locale.ROOT));
            upsert(seed, classesByKey);
        }
        warnAboutGlobalsAbsentFromSeed(seedNames);

        if (state == null) {
            state = new SeedState(SEED_NAME, file.version());
        } else {
            state.setVersion(file.version());
        }
        seedStateRepository.save(state);
    }

    private SeedSpellFile readFile() {
        Resource resource = resourceSupplier.get();
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, SeedSpellFile.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SRD spell seed file: " + resource, e);
        }
    }

    // The same lookup the class seed appliers use (SrdClassFeatureSeedApplier
    // .globalClass): by source key, global rows only.
    private CharacterClass globalClass(String sourceKey) {
        return classRepository.findBySourceKey(sourceKey)
                .filter(c -> c.getCampaignId() == null)
                .orElseThrow(() -> new IllegalStateException(
                        "SRD spell seed references class '" + sourceKey + "', which is not a global class"));
    }

    private void upsert(SeedSpell seed, Map<String, CharacterClass> classesByKey) {
        // The found branch is already scoped to campaignId IS NULL (the
        // query itself), and Spell's own campaignId field defaults to null
        // for a freshly constructed one -- no need to set it either way.
        Spell spell = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase(seed.name()).orElseGet(Spell::new);
        applyScalars(spell, seed);

        // Clear THEN FLUSH, then add -- never clear()+add within the same
        // flush (C1, EMPIRICALLY REPRODUCED). Hibernate schedules a
        // managed collection's new-row INSERTs before the orphanRemoval
        // DELETEs it owes for the rows clear() marked as removed, all
        // within one flush; a same-flush clear()+add therefore tries to
        // INSERT a row at a level the (not-yet-deleted) old row still
        // occupies, tripping spell_upcast_rows_spell_id_level_key -- the
        // ORDINARY case for any curated re-seed that doesn't move every
        // single upcast row to a new level, so it broke every v2+ apply.
        // saveAndFlush() here forces the DELETEs to actually hit the DB
        // before a single new row is added. upcastRows needs this because
        // of its (spell_id, level) UNIQUE key; damages carries no unique
        // key today but is cleared/flushed the same way for symmetry, so
        // this method stays a safe-by-construction template for every
        // E3-E6 child collection with a unique key, not one that happens
        // to work only because damages lacks one.
        spell.getDamages().clear();
        spell.getUpcastRows().clear();
        spellRepository.saveAndFlush(spell);

        addDamages(spell, seed);
        addUpcastRows(spell, seed);
        // Replaced, not merged. No flush between the two steps is needed:
        // class_spells is a plain join table behind a Set, which Hibernate
        // diffs row by row (a kept link is neither deleted nor re-inserted).
        Set<CharacterClass> classes = new HashSet<>();
        for (String key : seed.classes()) {
            classes.add(classesByKey.computeIfAbsent(key, this::globalClass));
        }
        spell.getCastingClasses().retainAll(classes);
        spell.getCastingClasses().addAll(classes);
        // Also flushed (not a plain save()): without an explicit flush here,
        // an IDENTITY child insert forces an out-of-band INSERT immediately
        // (needed to obtain the generated id) that bypasses the normal
        // flush action-queue -- so Hibernate's own post-flush processing
        // (which refreshes a managed collection's dirty-checking snapshot
        // to match what's now really in the DB) never runs. Left un-flushed,
        // the NEXT upsert() of this same spell would clear() a collection
        // whose stale snapshot still reads "empty", so the clear looks like
        // a no-op to Hibernate and the old row's DELETE is silently skipped
        // -- reproduced empirically while diagnosing C1.
        spellRepository.saveAndFlush(spell);
    }

    private void applyScalars(Spell spell, SeedSpell seed) {
        spell.setName(seed.name());
        spell.setLevel(seed.level());
        spell.setSchool(seed.school());
        spell.setCastingTime(seed.castingTime());
        spell.setCastingTimeAmount(seed.castingTimeAmount());
        spell.setRangeType(seed.rangeType());
        spell.setRangeFeet(seed.rangeFeet());
        spell.setAreaOfEffectShape(seed.areaOfEffectShape());
        spell.setAreaOfEffectSize(seed.areaOfEffectSize());
        spell.setAreaOfEffectSize2(seed.areaOfEffectSize2());
        spell.setVerbalComponent(seed.verbalComponent());
        spell.setSomaticComponent(seed.somaticComponent());
        spell.setMaterialComponent(seed.materialComponent());
        spell.setMaterialDescription(seed.materialDescription());
        spell.setConcentration(seed.concentration());
        spell.setRitual(seed.ritual());
        spell.setDuration(seed.duration());
        spell.setDurationUnit(seed.durationUnit());
        spell.setDescription(seed.description());
        spell.setHigherLevelDescription(seed.higherLevelDescription());
        spell.setAttackRoll(seed.attackRoll());
        spell.setSaveAbility(seed.saveAbility());
        spell.setTargetCount(seed.targetCount() == null ? 1 : seed.targetCount());
    }

    private void addDamages(Spell spell, SeedSpell seed) {
        for (SeedDamage d : seed.damages()) {
            Damage damage = new Damage(null, null, d.die(), d.amount(), d.baseDamage(), d.damageType());
            damage.setValueSource(d.valueSource());
            damage.setAbilityRef(d.abilityRef());
            damage.setCastQuantity(d.castQuantity() == null ? 1 : d.castQuantity());
            damage.setSpell(spell);
            spell.getDamages().add(damage);
        }
    }

    private void addUpcastRows(Spell spell, SeedSpell seed) {
        for (SeedUpcastRow row : seed.upcastRows()) {
            SpellUpcastRow upcastRow = new SpellUpcastRow();
            upcastRow.setSpell(spell);
            upcastRow.setLevel(row.level());
            upcastRow.setDieAmount(row.dieAmount());
            upcastRow.setDieType(row.dieType());
            upcastRow.setFlatDamage(row.flatDamage());
            upcastRow.setQuantityOfCasts(row.quantityOfCasts());
            upcastRow.setTargetCount(row.targetCount());
            upcastRow.setDuration(row.duration());
            upcastRow.setDurationUnit(row.durationUnit());
            upcastRow.setAreaSize(row.areaSize());
            upcastRow.setConcentration(row.concentration());
            spell.getUpcastRows().add(upcastRow);
        }
    }

    // Never-deletes: a global spell missing from the seed is left exactly
    // as it is -- this only logs, so a curation regression that drops a
    // spell from the file is visible in the boot log instead of silently
    // erasing a spell (or worse, silently going undetected).
    private void warnAboutGlobalsAbsentFromSeed(Set<String> seedNames) {
        for (Spell global : spellRepository.findByCampaignIdIsNull()) {
            if (!seedNames.contains(global.getName().toLowerCase(Locale.ROOT))) {
                log.warn("Global spell '{}' (id {}) is not present in the {} seed file; left untouched.",
                        global.getName(), global.getId(), SEED_NAME);
            }
        }
    }
}

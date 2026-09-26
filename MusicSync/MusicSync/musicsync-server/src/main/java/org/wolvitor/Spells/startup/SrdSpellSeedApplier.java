package org.wolvitor.Spells.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Locale;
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
// collections' clear()+add (cascade ALL + orphanRemoval on both, so the
// old rows are genuinely deleted, not just unlinked). Never deletes a
// spell, global or campaign-owned; a global spell absent from the seed is
// left untouched and logged at WARN. A campaign (homebrew) spell sharing a
// seed spell's name is never even looked up -- the match is scoped to
// campaignId IS NULL from the start.
@Component
@Slf4j
public class SrdSpellSeedApplier {

    static final String SEED_NAME = "srd-spells";
    private static final String DEFAULT_RESOURCE_PATH = "seed/srd-spells.json";

    private final SpellRepository spellRepository;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    public SrdSpellSeedApplier(SpellRepository spellRepository, SeedStateRepository seedStateRepository) {
        this(spellRepository, seedStateRepository, () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook (design Part 2): the seed resource is injectable so tests
    // can point the applier at a small doctored file -- including an
    // intentionally corrupt one for the failure-rollback clause -- instead
    // of always reading the real 319-spell committed file.
    public SrdSpellSeedApplier(SpellRepository spellRepository, SeedStateRepository seedStateRepository,
                                Supplier<Resource> resourceSupplier) {
        this.spellRepository = spellRepository;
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
        for (SeedSpell seed : file.spells()) {
            seedNames.add(seed.name().toLowerCase(Locale.ROOT));
            upsert(seed);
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

    private void upsert(SeedSpell seed) {
        // The found branch is already scoped to campaignId IS NULL (the
        // query itself), and Spell's own campaignId field defaults to null
        // for a freshly constructed one -- no need to set it either way.
        Spell spell = spellRepository.findByCampaignIdIsNullAndNameIgnoreCase(seed.name()).orElseGet(Spell::new);
        applyScalars(spell, seed);
        replaceDamages(spell, seed);
        replaceUpcastRows(spell, seed);
        spellRepository.save(spell);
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

    private void replaceDamages(Spell spell, SeedSpell seed) {
        spell.getDamages().clear();
        for (SeedDamage d : seed.damages()) {
            Damage damage = new Damage(null, null, d.die(), d.amount(), d.baseDamage(), d.damageType());
            damage.setValueSource(d.valueSource());
            damage.setAbilityRef(d.abilityRef());
            damage.setCastQuantity(d.castQuantity() == null ? 1 : d.castQuantity());
            damage.setSpell(spell);
            spell.getDamages().add(damage);
        }
    }

    private void replaceUpcastRows(Spell spell, SeedSpell seed) {
        spell.getUpcastRows().clear();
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

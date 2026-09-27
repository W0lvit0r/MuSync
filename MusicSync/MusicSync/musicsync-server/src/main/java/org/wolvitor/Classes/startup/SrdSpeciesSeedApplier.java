package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.startup.SeedSpeciesFile.Entry;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedAction;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedActionDamage;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedModification;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedOption;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedPassive;
import org.wolvitor.Classes.startup.SeedSpeciesFile.SeedSpellGrant;
import org.wolvitor.Classes.startup.SeedSpeciesFile.Selection;
import org.wolvitor.Classes.startup.SeedSpeciesFile.Uses;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SpellAccessType;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

// The transactional collaborator SrdSpeciesSeeder delegates into -- same
// two-bean split as SrdSpellSeeder/SrdSpellSeedApplier, for the same reason:
// the rollback must live on a proxied bean, the catch-and-continue outside it.
//
// Contract (umbrella seeding spec D12/D13, owner rulings S5):
//   - Version-skipped via seed_state ("srd-species"): skip when the stored
//     version is >= the file's (WARN when newer).
//   - Species matched by source_key, falling back to a global with the same
//     trimmed, case-insensitive name; parents are applied before leaves.
//   - Features (and a CHOICE's options) matched by their own source_key
//     inside the species, so ids stay stable for character links (D13).
//     Scalars are updated in place.
//   - Child collections with a unique key (feature_use_rows, and
//     feature_pick_counts on (feature_id, level); feature_selection_abilities
//     on (feature_id, ability)) are cleared, FLUSHED, then re-added -- never
//     clear()+add in one flush (E0's C1 incident, spec "Seeders"). Actions
//     and passives are replaced the same way. NOTE: replacing a passive
//     deletes its spell effects, and character_use_state cascades, so a
//     re-seed resets characters' spent species-spell uses (a Tiefling's
//     Hellish Rebuke). Only happens when a new seed version deploys.
//   - Never deletes a species or a feature. A seeded species' feature that
//     is no longer in the file is left as it is and logged at WARN.
//   - Never touches homebrew -- except S5: a homebrew species whose name a
//     seeded global takes is renamed once to "<name> (Homebrew)", and logged.
//   - Skills and spells resolve by name. A miss throws, so the whole apply
//     rolls back and seed_state is not bumped: the next boot retries instead
//     of recording a version with silently dropped effects.
@Component
@Slf4j
public class SrdSpeciesSeedApplier {

    static final String SEED_NAME = "srd-species";
    private static final String DEFAULT_RESOURCE_PATH = "seed/srd-species.json";

    private final SpeciesRepository speciesRepository;
    private final SpellRepository spellRepository;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    // Strict, like SrdSpellSeedApplier (I2): a missing or null primitive in a
    // doctored file fails loudly instead of defaulting to 0/false.
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    @Autowired
    public SrdSpeciesSeedApplier(SpeciesRepository speciesRepository, SpellRepository spellRepository,
                                 SkillDefinitionRepository skillDefinitionRepository,
                                 SeedStateRepository seedStateRepository) {
        this(speciesRepository, spellRepository, skillDefinitionRepository, seedStateRepository,
                () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook: point the applier at a small doctored file.
    public SrdSpeciesSeedApplier(SpeciesRepository speciesRepository, SpellRepository spellRepository,
                                 SkillDefinitionRepository skillDefinitionRepository,
                                 SeedStateRepository seedStateRepository, Supplier<Resource> resourceSupplier) {
        this.speciesRepository = speciesRepository;
        this.spellRepository = spellRepository;
        this.skillDefinitionRepository = skillDefinitionRepository;
        this.seedStateRepository = seedStateRepository;
        this.resourceSupplier = resourceSupplier;
    }

    @Transactional
    public void apply() {
        SeedSpeciesFile file = readFile();
        SeedState state = seedStateRepository.findById(SEED_NAME).orElse(null);
        if (state != null && state.getVersion() > file.version()) {
            log.warn("SRD species seed file version {} is older than the applied version {} -- skipping.",
                    file.version(), state.getVersion());
            return;
        }
        if (state != null && state.getVersion() == file.version()) {
            log.info("SRD species seed already at version {}; skipping.", file.version());
            return;
        }

        Map<String, Species> bySourceKey = new HashMap<>();
        for (Entry entry : file.entries()) {
            bySourceKey.put(entry.sourceKey(), upsert(entry, bySourceKey));
        }

        if (state == null) {
            state = new SeedState(SEED_NAME, file.version());
        } else {
            state.setVersion(file.version());
        }
        seedStateRepository.save(state);
    }

    private SeedSpeciesFile readFile() {
        Resource resource = resourceSupplier.get();
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, SeedSpeciesFile.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SRD species seed file: " + resource, e);
        }
    }

    private Species upsert(Entry entry, Map<String, Species> applied) {
        String normalized = entry.name().trim().toLowerCase(Locale.ROOT);
        Species species = speciesRepository.findBySourceKey(entry.sourceKey())
                .or(() -> speciesRepository.findGlobalByNormalizedName(normalized))
                .orElse(null);
        if (species == null) {
            renameCollidingHomebrew(entry.name(), normalized);
            species = new Species(null, null, null, entry.name());
        }

        Species parent = null;
        if (entry.parentSourceKey() != null) {
            parent = applied.get(entry.parentSourceKey());
            if (parent == null) {
                throw new IllegalStateException("Species '" + entry.sourceKey() + "' names parent '"
                        + entry.parentSourceKey() + "', which is not earlier in the seed file");
            }
        }
        species.setParent(parent);
        species.setName(entry.name());
        species.setDescription(entry.description());
        species.setCreatureType(entry.creatureType());
        species.setSourceKey(entry.sourceKey());
        // Element collections keyed by (species_id, value): retain + add
        // rather than clear + add, so an unchanged value is never deleted and
        // re-inserted in the same flush.
        species.getSizes().retainAll(entry.sizes());
        species.getSizes().addAll(entry.sizes());
        species.getSpellcastingAbilities().retainAll(entry.spellcastingAbilities());
        species.getSpellcastingAbilities().addAll(entry.spellcastingAbilities());

        // Phase 1: match or create every feature and option, set scalars, and
        // clear every replaced child collection. Then flush, so the clears'
        // DELETEs reach the database before any replacement row is inserted.
        Map<Feature, SeedFeature> features = new HashMap<>();
        Map<Feature, SeedOption> options = new HashMap<>();
        Set<String> seededKeys = new HashSet<>();
        for (SeedFeature seed : entry.features()) {
            seededKeys.add(seed.sourceKey());
            Feature feature = findOrCreateFeature(species, seed.sourceKey());
            applyFeatureScalars(feature, seed);
            clearChildren(feature);
            features.put(feature, seed);
            for (SeedOption seedOption : seed.options()) {
                seededKeys.add(seedOption.sourceKey());
                Feature option = findOrCreateOption(feature, seedOption.sourceKey());
                option.setName(seedOption.name());
                option.setDescription(seedOption.description());
                option.setLevel(seed.level());
                applyUsesScalars(option, seedOption.uses());
                clearChildren(option);
                options.put(option, seedOption);
            }
        }
        warnAboutUnseededFeatures(species, seededKeys);
        species = speciesRepository.saveAndFlush(species);

        // Phase 2: add the replacements, then flush again. Without this second
        // flush an IDENTITY insert's out-of-band INSERT leaves a stale
        // collection snapshot, and the next apply's clear() is skipped (C1).
        for (Map.Entry<Feature, SeedFeature> e : features.entrySet()) {
            addChildren(e.getKey(), e.getValue().uses(), e.getValue().actions(), e.getValue().passives());
            addSelectionChildren(e.getKey(), e.getValue().selection());
        }
        for (Map.Entry<Feature, SeedOption> e : options.entrySet()) {
            addChildren(e.getKey(), e.getValue().uses(), e.getValue().actions(), e.getValue().passives());
        }
        return speciesRepository.saveAndFlush(species);
    }

    // Owner ruling S5. Only runs when the global is new: an existing global
    // already owns the name, so no homebrew can have taken it since (D5).
    private void renameCollidingHomebrew(String name, String normalized) {
        for (Species homebrew : speciesRepository.findHomebrewByNormalizedName(normalized)) {
            String renamed = freeHomebrewName(homebrew.getCampaignId(), name);
            log.warn("Homebrew species '{}' (id {}, campaign {}) renamed to '{}': the SRD species seed adds a "
                    + "global species with that name.", homebrew.getName(), homebrew.getId(), homebrew.getCampaignId(), renamed);
            homebrew.setName(renamed);
            speciesRepository.save(homebrew);
        }
    }

    private String freeHomebrewName(Long campaignId, String name) {
        Set<String> taken = new HashSet<>();
        speciesRepository.findByCampaignIdOrderByIdAsc(campaignId)
                .forEach(s -> taken.add(s.getName().trim().toLowerCase(Locale.ROOT)));
        String candidate = name + " (Homebrew)";
        for (int n = 2; taken.contains(candidate.toLowerCase(Locale.ROOT)); n++) {
            candidate = name + " (Homebrew " + n + ")";
        }
        return candidate;
    }

    private static Feature findOrCreateFeature(Species species, String sourceKey) {
        for (Feature f : species.getFeatures()) {
            if (sourceKey.equals(f.getSourceKey())) return f;
        }
        Feature feature = new Feature(null, null, 1, null, null, null, new ArrayList<>(), new ArrayList<>());
        feature.setSourceKey(sourceKey);
        species.adopt(feature);
        species.getFeatures().add(feature);
        return feature;
    }

    private static Feature findOrCreateOption(Feature choice, String sourceKey) {
        for (Feature o : choice.getOptions()) {
            if (sourceKey.equals(o.getSourceKey())) return o;
        }
        Feature option = new Feature(null, null, choice.getLevel(), null, null, null, new ArrayList<>(), new ArrayList<>());
        option.setSourceKey(sourceKey);
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(choice);
        choice.getOptions().add(option);
        return option;
    }

    private static void applyFeatureScalars(Feature feature, SeedFeature seed) {
        feature.setName(seed.name());
        feature.setLevel(seed.level());
        feature.setDescription(seed.description());
        feature.setKind(seed.kind());
        applyUsesScalars(feature, seed.uses());
        Selection s = seed.selection();
        feature.setSelectionType(s == null ? null : s.type());
        feature.setProficiencyCategory(s == null ? null : s.proficiencyCategory());
        feature.setAbilityPurpose(s == null ? null : s.abilityPurpose());
        feature.setAllowRepeat(s != null && s.allowRepeat());
        feature.setSpellLevel(s == null ? null : s.spellLevel());
        feature.setSpellClass(null);
    }

    private static void applyUsesScalars(Feature feature, Uses uses) {
        feature.setUsesSource(uses == null ? null : uses.source());
        feature.setUsesFlat(uses == null ? null : uses.flat());
        feature.setUsesAbility(uses == null ? null : uses.ability());
        feature.setUsesPerLevelMultiplier(uses == null ? null : uses.perLevelMultiplier());
        feature.setRegainAt(uses == null ? null : uses.regainAt());
    }

    private static void clearChildren(Feature feature) {
        feature.getUseRows().clear();
        feature.getPickCounts().clear();
        feature.getSelectionAbilities().clear();
        if (feature.getActions() == null) feature.setActions(new ArrayList<>());
        if (feature.getPassives() == null) feature.setPassives(new ArrayList<>());
        feature.getActions().clear();
        feature.getPassives().clear();
    }

    private void addSelectionChildren(Feature feature, Selection selection) {
        if (selection == null) return;
        feature.getSelectionAbilities().addAll(selection.abilities());
        for (SeedSpeciesFile.PickCount row : selection.pickCounts()) {
            feature.getPickCounts().add(new FeaturePickCount(null, feature, row.level(), row.picks()));
        }
    }

    private void addChildren(Feature feature, Uses uses, List<SeedAction> actions, List<SeedPassive> passives) {
        if (uses != null) {
            for (SeedSpeciesFile.UseRow row : uses.rows()) {
                feature.getUseRows().add(new FeatureUseRow(null, feature, row.level(), row.maxUses()));
            }
        }
        for (SeedAction seed : actions) {
            Action action = new Action(null, feature, seed.actionType(), seed.attack(), seed.description(), null,
                    seed.mainAbility(), seed.range(), seed.durationAmount(), seed.durationUnit(), new ArrayList<>());
            action.setName(seed.name());
            action.setUseCost(seed.useCost());
            for (SeedActionDamage d : seed.damages()) {
                Damage damage = new Damage(null, action, d.die(), d.amount(), d.baseDamage(), d.damageType());
                damage.setValueSource(d.valueSource());
                damage.setAbilityRef(d.abilityRef());
                damage.setCastQuantity(d.castQuantity());
                for (SeedSpeciesFile.ScalingRow r : d.scalingRows()) {
                    damage.getScalingRows().add(new DamageScalingRow(null, damage, r.level(), r.amount(), r.die(), r.flatDamage()));
                }
                action.getDamages().add(damage);
            }
            feature.getActions().add(action);
        }
        for (SeedPassive seed : passives) {
            Passive passive = new Passive(null, feature, seed.name(), seed.description(),
                    new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            for (SeedModification m : seed.modifications()) {
                ModificationEffect effect = new ModificationEffect();
                effect.setPassive(passive);
                effect.setTargetType(m.targetType());
                effect.setAdjustableValue(m.adjustableValue());
                effect.setSkillDefinition(m.skill() == null ? null : skill(m.skill()));
                effect.setSavingThrowAbility(m.savingThrowAbility());
                effect.setSpeedType(m.speedType());
                effect.setSenseType(m.senseType());
                effect.setType(m.type());
                effect.setValueSource(m.valueSource());
                effect.setFlatValue(m.flatValue());
                effect.setSourceAbility(m.sourceAbility());
                effect.setLabel(m.label());
                passive.getModificationEffects().add(effect);
            }
            for (SeedSpeciesFile.SeedCondition c : seed.conditions()) {
                ConditionEffect effect = new ConditionEffect();
                effect.setPassive(passive);
                effect.setCondition(c.condition());
                effect.setMode(c.mode());
                passive.getConditionEffects().add(effect);
            }
            for (SeedSpellGrant g : seed.spells()) {
                SpellEffect effect = new SpellEffect();
                effect.setPassive(passive);
                effect.setSpell(spell(g.spellName()));
                effect.setAccessType(g.accessType());
                effect.setMaxUses(g.accessType() == SpellAccessType.LIMITED ? g.maxUses() : null);
                effect.setRegainAt(g.accessType() == SpellAccessType.LIMITED ? g.regainAt() : null);
                effect.setUseCost(1);
                passive.getSpellEffects().add(effect);
            }
            feature.getPassives().add(passive);
        }
    }

    private SkillDefinition skill(String name) {
        return skillDefinitionRepository.findByNameIgnoreCase(name).orElseThrow(() -> new IllegalStateException(
                "SRD species seed references skill '" + name + "', which is not in skill_definitions"));
    }

    private Spell spell(String name) {
        return spellRepository.findByCampaignIdIsNullAndNameIgnoreCase(name).orElseThrow(() -> new IllegalStateException(
                "SRD species seed references spell '" + name + "', which is not a global spell"));
    }

    private static void warnAboutUnseededFeatures(Species species, Set<String> seededKeys) {
        for (Feature f : species.getFeatures()) {
            if (f.getSourceKey() == null || !seededKeys.contains(f.getSourceKey())) {
                log.warn("Feature '{}' (id {}) of global species '{}' is not in the {} seed file; left untouched.",
                        f.getName(), f.getId(), species.getName(), SEED_NAME);
            }
        }
    }
}

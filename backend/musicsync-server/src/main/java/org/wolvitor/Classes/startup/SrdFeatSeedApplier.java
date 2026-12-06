package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.Classes.startup.SeedFeatFile.Entry;
import org.wolvitor.Classes.startup.SeedFeatFile.Option;
import org.wolvitor.Classes.startup.SeedFeatFile.Part;
import org.wolvitor.Classes.startup.SeedFeatFile.Prerequisite;
import org.wolvitor.Classes.startup.SeedFeatFile.Selection;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.FeatureKind;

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

// The transactional collaborator SrdFeatSeeder delegates into (same two-bean
// split as the spell and species seeders, for the same rollback reason).
//
// Contract (umbrella seeding spec D12/D13; owner ruling S5, as for species):
//   - Version-skipped via seed_state ("srd-feats"): skip when the stored
//     version is >= the file's (WARN when newer).
//   - Feats matched by source_key, falling back to a global with the same
//     trimmed, case-insensitive name. A new global renames a homebrew feat of
//     the same name to "<name> (Homebrew)" once, logged: the PDF import links
//     feats by name (feats D13), so two visible "Tough"s would be ambiguous.
//   - Parts, options and nested Selections are matched by their own
//     source_key and updated IN PLACE, never recreated or deleted: a
//     character's picks reference option and Selection rows with ON DELETE
//     RESTRICT (character_feat_picks), and ids must stay stable (D13).
//     Anything the file no longer has is left as it is and logged at WARN.
//   - Replaced children follow SeedFeatureWriter's clear -> flush -> add
//     (feature_use_rows and feature_pick_counts are unique on
//     (feature_id, level); feature_selection_abilities on (feature_id,
//     ability)). Prerequisites are replaced the same way, after every feat of
//     the file exists, so a FEAT prerequisite can name any seeded feat.
//   - Spell classes (SPELLS Selections, D7) resolve to global classes by
//     source key; a miss throws, rolling the whole apply back.
@Component
@Slf4j
public class SrdFeatSeedApplier {

    public static final String SEED_NAME = "srd-feats";
    public static final String DEFAULT_RESOURCE_PATH = "seed/srd-feats.json";

    private final FeatRepository featRepository;
    private final CharacterClassRepository classRepository;
    private final SeedFeatureWriter writer;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    @Autowired
    public SrdFeatSeedApplier(FeatRepository featRepository, CharacterClassRepository classRepository,
                              SeedFeatureWriter writer, SeedStateRepository seedStateRepository) {
        this(featRepository, classRepository, writer, seedStateRepository,
                () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook: point the applier at a small doctored file.
    public SrdFeatSeedApplier(FeatRepository featRepository, CharacterClassRepository classRepository,
                              SeedFeatureWriter writer, SeedStateRepository seedStateRepository,
                              Supplier<Resource> resourceSupplier) {
        this.featRepository = featRepository;
        this.classRepository = classRepository;
        this.writer = writer;
        this.seedStateRepository = seedStateRepository;
        this.resourceSupplier = resourceSupplier;
    }

    @Transactional
    public void apply() {
        SeedFeatFile file = readFile();
        SeedState state = seedStateRepository.findById(SEED_NAME).orElse(null);
        if (state != null && state.getVersion() > file.version()) {
            log.warn("SRD feat seed file version {} is older than the applied version {} -- skipping.",
                    file.version(), state.getVersion());
            return;
        }
        if (state != null && state.getVersion() == file.version()) {
            log.info("SRD feat seed already at version {}; skipping.", file.version());
            return;
        }

        Map<String, Feat> bySourceKey = new HashMap<>();
        for (Entry entry : file.entries()) {
            bySourceKey.put(entry.sourceKey(), upsert(entry));
        }
        for (Entry entry : file.entries()) {
            replacePrerequisites(bySourceKey.get(entry.sourceKey()), entry.prerequisites(), bySourceKey);
        }

        if (state == null) {
            state = new SeedState(SEED_NAME, file.version());
        } else {
            state.setVersion(file.version());
        }
        seedStateRepository.save(state);
    }

    private SeedFeatFile readFile() {
        Resource resource = resourceSupplier.get();
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, SeedFeatFile.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SRD feat seed file: " + resource, e);
        }
    }

    // Work collected in phase 1 (match + scalars + clear) and replayed in
    // phase 3 (add), with a flush between them.
    private record PendingPart(Feature feature, Part seed) {
    }

    private record PendingOption(Feature option, Option seed) {
    }

    private Feat upsert(Entry entry) {
        String normalized = entry.name().trim().toLowerCase(Locale.ROOT);
        Feat feat = featRepository.findBySourceKey(entry.sourceKey())
                .or(() -> featRepository.findGlobalByNormalizedName(normalized))
                .orElse(null);
        if (feat == null) {
            renameCollidingHomebrew(entry.name(), normalized);
            feat = new Feat(null, null, entry.name());
        }
        feat.setName(entry.name());
        feat.setDescription(entry.description());
        feat.setRepeatable(entry.repeatable());
        feat.setSourceKey(entry.sourceKey());

        List<PendingPart> parts = new ArrayList<>();
        List<PendingOption> options = new ArrayList<>();
        Set<String> seededKeys = new HashSet<>();
        for (Part seed : entry.parts()) {
            Feat owner = feat;
            Feature feature = findOrCreate(feat.getFeatures(), seed.sourceKey(), () -> {
                Feature created = newFeature(seed.sourceKey());
                owner.adopt(created);
                owner.getFeatures().add(created);
                return created;
            });
            preparePart(feature, seed, parts, options, seededKeys);
        }
        warnAboutUnseeded(feat, seededKeys);
        // Persist a NEW feat (save() keeps the instances); only flush one that
        // was loaded. save() on a loaded one would MERGE it, and merge copies
        // each new feature into a fresh managed instance -- phase 3 would then
        // add children to the stale originals and they'd never be written.
        if (feat.getId() == null) {
            featRepository.save(feat);
        }
        featRepository.flush();

        for (PendingPart p : parts) {
            writer.addChildren(p.feature(), p.seed().uses(), p.seed().actions(), p.seed().passives());
            addSelectionChildren(p.feature(), p.seed().selection());
        }
        for (PendingOption o : options) {
            writer.addChildren(o.option(), o.seed().uses(), o.seed().actions(), o.seed().passives());
        }
        featRepository.flush();
        return feat;
    }

    // A top-level part or a nested Selection: scalars, then clear its
    // replaced children; recurse into options and their nested Selections.
    private void preparePart(Feature feature, Part seed, List<PendingPart> parts, List<PendingOption> options,
                             Set<String> seededKeys) {
        seededKeys.add(seed.sourceKey());
        feature.setName(seed.name());
        feature.setDescription(seed.description());
        feature.setLevel(1); // feats D5: no levels
        feature.setKind(seed.kind());
        writer.applyUsesScalars(feature, seed.uses());
        applySelectionScalars(feature, seed.selection());
        writer.clearChildren(feature);
        parts.add(new PendingPart(feature, seed));

        for (Option seedOption : seed.options()) {
            seededKeys.add(seedOption.sourceKey());
            Feature option = findOrCreate(feature.getOptions(), seedOption.sourceKey(), () -> {
                Feature created = newFeature(seedOption.sourceKey());
                created.setKind(FeatureKind.OPTION);
                created.setParentFeature(feature);
                feature.getOptions().add(created);
                return created;
            });
            option.setName(seedOption.name());
            option.setDescription(seedOption.description());
            option.setLevel(1);
            writer.applyUsesScalars(option, seedOption.uses());
            writer.clearChildren(option);
            options.add(new PendingOption(option, seedOption));

            // D6: an option's nested Selections live in its own options list.
            for (Part nested : seedOption.selections()) {
                Feature selection = findOrCreate(option.getOptions(), nested.sourceKey(), () -> {
                    Feature created = newFeature(nested.sourceKey());
                    created.setParentFeature(option);
                    option.getOptions().add(created);
                    return created;
                });
                preparePart(selection, nested, parts, options, seededKeys);
            }
        }
    }

    private static Feature newFeature(String sourceKey) {
        Feature feature = new Feature(null, null, 1, null, null, null, new ArrayList<>(), new ArrayList<>());
        feature.setSourceKey(sourceKey);
        return feature;
    }

    private static Feature findOrCreate(List<Feature> candidates, String sourceKey, Supplier<Feature> create) {
        for (Feature f : candidates) {
            if (sourceKey.equals(f.getSourceKey())) return f;
        }
        return create.get();
    }

    private void applySelectionScalars(Feature feature, Selection s) {
        feature.setSelectionType(s == null ? null : s.type());
        feature.setProficiencyCategory(s == null ? null : s.proficiencyCategory());
        feature.setAbilityPurpose(s == null ? null : s.abilityPurpose());
        feature.setAllowRepeat(s != null && s.allowRepeat());
        feature.setSpellLevel(s == null ? null : s.spellLevel());
        feature.setSpellClass(s == null || s.spellClass() == null ? null : spellClass(s.spellClass()));
        feature.setSecondProficiencyCategory(s == null ? null : s.secondProficiencyCategory());
        feature.setGrantsSavingThrow(s != null && s.grantsSavingThrow());
        writer.applySpellChoice(feature, s != null && s.ritualOnly(), s != null && s.attackRollOnly(),
                s == null ? null : s.spellAccess(), s == null ? null : s.spellUses(),
                s == null ? null : s.spellRegainAt());
    }

    private CharacterClass spellClass(String sourceKey) {
        return classRepository.findBySourceKey(sourceKey)
                .filter(c -> c.getCampaignId() == null)
                .orElseThrow(() -> new IllegalStateException(
                        "SRD feat seed references class '" + sourceKey + "', which is not a global class"));
    }

    // Feats D8: exactly one pick-count row, at level 1.
    private static void addSelectionChildren(Feature feature, Selection selection) {
        if (selection == null) return;
        feature.getSelectionAbilities().addAll(selection.abilities());
        feature.getPickCounts().add(new FeaturePickCount(null, feature, 1, selection.picks()));
    }

    private void replacePrerequisites(Feat feat, List<Prerequisite> seeds, Map<String, Feat> seeded) {
        feat.getPrerequisites().clear();
        featRepository.saveAndFlush(feat);
        int position = 0;
        for (Prerequisite seed : seeds) {
            FeatPrerequisite prerequisite = new FeatPrerequisite(null, feat, position++, seed.type());
            prerequisite.setValue(seed.value());
            prerequisite.getAbilities().addAll(seed.abilities());
            prerequisite.setProficiencyCategory(seed.proficiencyCategory());
            prerequisite.setProficiencyValue(seed.proficiencyValue());
            prerequisite.setText(seed.text());
            if (seed.requiredFeat() != null) {
                Feat required = seeded.get(seed.requiredFeat());
                if (required == null) {
                    throw new IllegalStateException("Feat '" + feat.getSourceKey() + "' requires feat '"
                            + seed.requiredFeat() + "', which is not in the seed file");
                }
                prerequisite.setRequiredFeat(required);
            }
            feat.getPrerequisites().add(prerequisite);
        }
        featRepository.saveAndFlush(feat);
    }

    // S5 applied to feats. Only for a brand-new global: an existing global
    // already owns the name, and feats D2 keeps homebrew from taking it.
    private void renameCollidingHomebrew(String name, String normalized) {
        for (Feat homebrew : featRepository.findHomebrewByNormalizedName(normalized)) {
            Set<String> taken = new HashSet<>();
            featRepository.findByCampaignIdOrderByIdAsc(homebrew.getCampaignId())
                    .forEach(f -> taken.add(f.getName().trim().toLowerCase(Locale.ROOT)));
            String renamed = name + " (Homebrew)";
            for (int n = 2; taken.contains(renamed.toLowerCase(Locale.ROOT)); n++) {
                renamed = name + " (Homebrew " + n + ")";
            }
            log.warn("Homebrew feat '{}' (id {}, campaign {}) renamed to '{}': the SRD feat seed adds a global feat "
                    + "with that name.", homebrew.getName(), homebrew.getId(), homebrew.getCampaignId(), renamed);
            homebrew.setName(renamed);
            featRepository.save(homebrew);
        }
    }

    private static void warnAboutUnseeded(Feat feat, Set<String> seededKeys) {
        List<Feature> all = new ArrayList<>();
        collect(feat.getFeatures(), all);
        for (Feature f : all) {
            if (f.getSourceKey() == null || !seededKeys.contains(f.getSourceKey())) {
                log.warn("Part '{}' (id {}) of global feat '{}' is not in the {} seed file; left untouched.",
                        f.getName(), f.getId(), feat.getName(), SEED_NAME);
            }
        }
    }

    private static void collect(List<Feature> features, List<Feature> into) {
        for (Feature f : features) {
            into.add(f);
            collect(f.getOptions(), into);
        }
    }
}

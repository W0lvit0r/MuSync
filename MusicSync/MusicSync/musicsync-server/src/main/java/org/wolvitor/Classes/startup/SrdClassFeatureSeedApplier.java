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
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.Entry;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.PickCount;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.SeedOption;
import org.wolvitor.Classes.startup.SeedClassFeatureFile.Selection;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.FeatureKind;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

// The transactional collaborator SrdClassFeatureSeeder delegates into (same
// two-bean split as the other content seeders, for the same rollback reason).
//
// Contract (umbrella seeding spec D12/D13/D14):
//   - Version-skipped via seed_state ("srd-class-features").
//   - Each entry's class is a GLOBAL class, resolved by source key (seeded by
//     GlobalClassSeeder, order 0); a miss throws and rolls the whole apply
//     back. Only the class's feature list is written: its name, hit die,
//     abilities, caster progression and spell budgets are GlobalClassSeeder's
//     and ClassSpellBudgetSeeder's, and its SUBCLASS_SELECTION feature is
//     SubclassSelectionSeeder's -- never touched or warned about here.
//   - Features, options and nested Selections are matched by source_key and
//     updated IN PLACE, never recreated or deleted: ids must stay stable
//     (D13). Feat picks reference option and Selection rows with ON DELETE
//     RESTRICT; character picks (V37) cascade on delete, so a recreated row
//     would silently drop every character's pick of it. Anything the file no
//     longer has is left and logged at WARN.
//   - Replaced children follow SeedFeatureWriter's clear -> flush -> add
//     (feature_use_rows and feature_pick_counts are unique on
//     (feature_id, level); feature_selection_abilities on (feature_id,
//     ability)); a PROFICIENCY choice's allowed list is replaced the same way.
//   - Spell classes (SPELLS Selections) resolve to global classes by source
//     key; a miss throws.
@Component
@Slf4j
public class SrdClassFeatureSeedApplier {

    public static final String SEED_NAME = "srd-class-features";
    public static final String DEFAULT_RESOURCE_PATH = "seed/srd-class-features.json";

    private final CharacterClassRepository classRepository;
    private final SeedFeatureWriter writer;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    @Autowired
    public SrdClassFeatureSeedApplier(CharacterClassRepository classRepository, SeedFeatureWriter writer,
                                      SeedStateRepository seedStateRepository) {
        this(classRepository, writer, seedStateRepository, () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook: point the applier at a small doctored file.
    public SrdClassFeatureSeedApplier(CharacterClassRepository classRepository, SeedFeatureWriter writer,
                                      SeedStateRepository seedStateRepository, Supplier<Resource> resourceSupplier) {
        this.classRepository = classRepository;
        this.writer = writer;
        this.seedStateRepository = seedStateRepository;
        this.resourceSupplier = resourceSupplier;
    }

    @Transactional
    public void apply() {
        SeedClassFeatureFile file = readFile();
        SeedState state = seedStateRepository.findById(SEED_NAME).orElse(null);
        if (state != null && state.getVersion() > file.version()) {
            log.warn("SRD class feature seed file version {} is older than the applied version {} -- skipping.",
                    file.version(), state.getVersion());
            return;
        }
        if (state != null && state.getVersion() == file.version()) {
            log.info("SRD class feature seed already at version {}; skipping.", file.version());
            return;
        }

        for (Entry entry : file.entries()) {
            apply(entry);
        }

        if (state == null) {
            state = new SeedState(SEED_NAME, file.version());
        } else {
            state.setVersion(file.version());
        }
        seedStateRepository.save(state);
    }

    private SeedClassFeatureFile readFile() {
        Resource resource = resourceSupplier.get();
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, SeedClassFeatureFile.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SRD class feature seed file: " + resource, e);
        }
    }

    private CharacterClass globalClass(String sourceKey) {
        return classRepository.findBySourceKey(sourceKey)
                .filter(c -> c.getCampaignId() == null)
                .orElseThrow(() -> new IllegalStateException(
                        "SRD class feature seed references class '" + sourceKey + "', which is not a global class"));
    }

    // Work collected in phase 1 (match + scalars + clear) and replayed in
    // phase 3 (add), with a flush between them.
    private record PendingFeature(Feature feature, SeedFeature seed) {
    }

    private record PendingOption(Feature option, SeedOption seed) {
    }

    private void apply(Entry entry) {
        CharacterClass cls = globalClass(entry.classKey());
        List<PendingFeature> features = new ArrayList<>();
        List<PendingOption> options = new ArrayList<>();
        Set<String> seededKeys = new HashSet<>();
        for (SeedFeature seed : entry.features()) {
            Feature feature = findOrCreate(cls.getFeatures(), seed.sourceKey(), () -> {
                Feature created = newFeature(seed.sourceKey());
                cls.adopt(created);
                cls.getFeatures().add(created);
                return created;
            });
            prepare(feature, seed, features, options, seededKeys);
        }
        warnAboutUnseeded(cls, seededKeys);
        // The class is already managed (it was loaded, never created here):
        // flush, don't save. save() would MERGE it, and merge cascades copy
        // each new feature into a fresh managed instance -- phase 3 would then
        // add children to the stale originals and they'd never be written.
        classRepository.flush();

        for (PendingFeature p : features) {
            writer.addChildren(p.feature(), p.seed().uses(), p.seed().actions(), p.seed().passives());
            addSelectionChildren(p.feature(), p.seed().selection());
        }
        for (PendingOption o : options) {
            writer.addChildren(o.option(), o.seed().uses(), o.seed().actions(), o.seed().passives());
        }
        classRepository.flush();
    }

    // A class feature or a nested Selection: scalars, then clear its replaced
    // children; recurse into options and their nested Selections.
    private void prepare(Feature feature, SeedFeature seed, List<PendingFeature> features,
                         List<PendingOption> options, Set<String> seededKeys) {
        seededKeys.add(seed.sourceKey());
        feature.setName(seed.name());
        feature.setLevel(seed.level());
        feature.setDescription(seed.description());
        feature.setKind(seed.kind());
        writer.applyUsesScalars(feature, seed.uses());
        applySelectionScalars(feature, seed.selection());
        writer.clearChildren(feature);
        features.add(new PendingFeature(feature, seed));

        for (SeedOption seedOption : seed.options()) {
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
            option.setLevel(seed.level());
            writer.applyUsesScalars(option, seedOption.uses());
            writer.clearChildren(option);
            options.add(new PendingOption(option, seedOption));

            // Feats D6: an option's nested Selections live in its own options list.
            for (SeedFeature nested : seedOption.selections()) {
                Feature selection = findOrCreate(option.getOptions(), nested.sourceKey(), () -> {
                    Feature created = newFeature(nested.sourceKey());
                    created.setParentFeature(option);
                    option.getOptions().add(created);
                    return created;
                });
                prepare(selection, nested, features, options, seededKeys);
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
        feature.setSpellClass(s == null || s.spellClass() == null ? null : globalClass(s.spellClass()));
        writer.applyProficiencySelection(feature, s == null ? null : s.proficiencyLevel(),
                s == null ? null : s.classScope(), s != null && s.requiresProficiency());
        writer.applySpellChoice(feature, s != null && s.ritualOnly(), s != null && s.attackRollOnly(),
                s == null ? null : s.spellAccess(), s == null ? null : s.spellUses(),
                s == null ? null : s.spellRegainAt());
    }

    private void addSelectionChildren(Feature feature, Selection selection) {
        if (selection == null) return;
        feature.getSelectionAbilities().addAll(selection.abilities());
        for (PickCount row : selection.pickCounts()) {
            feature.getPickCounts().add(new FeaturePickCount(null, feature, row.level(), row.picks()));
        }
        writer.addAllowedValues(feature, selection.allowedValues(), selection.allowedSkills());
    }

    private static void warnAboutUnseeded(CharacterClass cls, Set<String> seededKeys) {
        List<Feature> all = new ArrayList<>();
        collect(cls.getFeatures(), all);
        for (Feature f : all) {
            if (f.getKind() == FeatureKind.SUBCLASS_SELECTION) continue;
            if (f.getSourceKey() == null || !seededKeys.contains(f.getSourceKey())) {
                log.warn("Feature '{}' (id {}) of global class '{}' is not in the {} seed file; left untouched.",
                        f.getName(), f.getId(), cls.getName(), SEED_NAME);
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

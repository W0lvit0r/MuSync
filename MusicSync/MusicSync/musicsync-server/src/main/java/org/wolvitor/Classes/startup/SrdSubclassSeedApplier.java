package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.startup.SeedSubclassFile.Budget;
import org.wolvitor.Classes.startup.SeedSubclassFile.Entry;
import org.wolvitor.Classes.startup.SeedSubclassFile.SeedFeature;
import org.wolvitor.Classes.startup.SeedSubclassFile.SeedOption;
import org.wolvitor.Classes.startup.SeedSubclassFile.Selection;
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

// The transactional collaborator SrdSubclassSeeder delegates into (same
// two-bean split as the other content seeders, for the same rollback reason).
//
// Contract (umbrella seeding spec D12/D13; owner ruling F1/S5):
//   - Version-skipped via seed_state ("srd-subclasses").
//   - A subclass's parent is a GLOBAL class, resolved by source key (seeded
//     by GlobalClassSeeder, order 0); a miss throws and rolls back. The
//     spell class of a SPELLS Selection resolves the same way.
//   - Subclasses matched by source_key, falling back to a global subclass of
//     the same parent with the same trimmed, case-insensitive name. A new
//     global renames a same-named homebrew subclass attached to the same
//     global class to "<name> (Homebrew)" once, logged (D10 keeps names unique
//     within a class's set, and the PDF import links by name).
//   - Features and options matched by source_key and updated in place (ids
//     stay stable for character links, D13); never deleted -- anything the
//     file dropped is left and logged at WARN.
//   - Unique-keyed children follow SeedFeatureWriter's clear -> flush -> add.
//   - Subclass-scoped budget rows (third casters, D5) use the
//     keep-matching-levels idiom: a row at a level the file still has is
//     updated in place, a new level is added, a level the file dropped is
//     removed -- so (class_id, subclass_id, class_level) is never inserted
//     twice in one flush.
@Component
@Slf4j
public class SrdSubclassSeedApplier {

    public static final String SEED_NAME = "srd-subclasses";
    public static final String DEFAULT_RESOURCE_PATH = "seed/srd-subclasses.json";

    private final SubclassRepository subclassRepository;
    private final CharacterClassRepository classRepository;
    private final ClassSpellBudgetRepository budgetRepository;
    private final SeedFeatureWriter writer;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    @Autowired
    public SrdSubclassSeedApplier(SubclassRepository subclassRepository, CharacterClassRepository classRepository,
                                  ClassSpellBudgetRepository budgetRepository, SeedFeatureWriter writer,
                                  SeedStateRepository seedStateRepository) {
        this(subclassRepository, classRepository, budgetRepository, writer, seedStateRepository,
                () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook: point the applier at a small doctored file.
    public SrdSubclassSeedApplier(SubclassRepository subclassRepository, CharacterClassRepository classRepository,
                                  ClassSpellBudgetRepository budgetRepository, SeedFeatureWriter writer,
                                  SeedStateRepository seedStateRepository, Supplier<Resource> resourceSupplier) {
        this.subclassRepository = subclassRepository;
        this.classRepository = classRepository;
        this.budgetRepository = budgetRepository;
        this.writer = writer;
        this.seedStateRepository = seedStateRepository;
        this.resourceSupplier = resourceSupplier;
    }

    @Transactional
    public void apply() {
        SeedSubclassFile file = readFile();
        SeedState state = seedStateRepository.findById(SEED_NAME).orElse(null);
        if (state != null && state.getVersion() > file.version()) {
            log.warn("SRD subclass seed file version {} is older than the applied version {} -- skipping.",
                    file.version(), state.getVersion());
            return;
        }
        if (state != null && state.getVersion() == file.version()) {
            log.info("SRD subclass seed already at version {}; skipping.", file.version());
            return;
        }

        for (Entry entry : file.entries()) {
            Subclass subclass = upsert(entry);
            replaceBudgets(subclass, entry.budgets());
        }

        if (state == null) {
            state = new SeedState(SEED_NAME, file.version());
        } else {
            state.setVersion(file.version());
        }
        seedStateRepository.save(state);
    }

    private SeedSubclassFile readFile() {
        Resource resource = resourceSupplier.get();
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, SeedSubclassFile.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SRD subclass seed file: " + resource, e);
        }
    }

    private CharacterClass globalClass(String sourceKey) {
        return classRepository.findBySourceKey(sourceKey)
                .filter(c -> c.getCampaignId() == null)
                .orElseThrow(() -> new IllegalStateException(
                        "SRD subclass seed references class '" + sourceKey + "', which is not a global class"));
    }

    private Subclass upsert(Entry entry) {
        CharacterClass parent = globalClass(entry.parentClass());
        String normalized = entry.name().trim().toLowerCase(Locale.ROOT);
        Subclass subclass = subclassRepository.findBySourceKey(entry.sourceKey())
                .or(() -> subclassRepository.findGlobalByParentAndNormalizedName(parent.getId(), normalized))
                .orElse(null);
        if (subclass == null) {
            renameCollidingHomebrew(parent, entry.name(), normalized);
            subclass = new Subclass(null, parent, null, entry.name());
        }
        subclass.setParentClass(parent);
        subclass.setName(entry.name());
        subclass.setSourceKey(entry.sourceKey());
        subclass.setCasterProgression(entry.casterProgression());
        subclass.setSpellcastingAbility(entry.spellcastingAbility());
        subclass.setSpellListClass(entry.spellListClass() == null ? null : globalClass(entry.spellListClass()));

        // Phase 1: match or create, scalars, clear replaced children.
        Map<Feature, SeedFeature> features = new HashMap<>();
        Map<Feature, SeedOption> options = new HashMap<>();
        Set<String> seededKeys = new HashSet<>();
        for (SeedFeature seed : entry.features()) {
            seededKeys.add(seed.sourceKey());
            Feature feature = findOrCreateFeature(subclass, seed.sourceKey());
            feature.setName(seed.name());
            feature.setLevel(seed.level());
            feature.setDescription(seed.description());
            feature.setKind(seed.kind());
            writer.applyUsesScalars(feature, seed.uses());
            applySelectionScalars(feature, seed.selection());
            writer.clearChildren(feature);
            features.put(feature, seed);
            for (SeedOption seedOption : seed.options()) {
                seededKeys.add(seedOption.sourceKey());
                Feature option = findOrCreateOption(feature, seedOption.sourceKey());
                option.setName(seedOption.name());
                option.setDescription(seedOption.description());
                option.setLevel(seed.level());
                writer.applyUsesScalars(option, seedOption.uses());
                writer.clearChildren(option);
                options.put(option, seedOption);
            }
        }
        warnAboutUnseeded(subclass, seededKeys);
        // Persist a NEW subclass (save() keeps the instances); only flush one that
        // was loaded. save() on a loaded one would MERGE it, and merge copies
        // each new feature into a fresh managed instance -- phase 3 would then
        // add children to the stale originals and they'd never be written.
        if (subclass.getId() == null) {
            subclassRepository.save(subclass);
        }
        subclassRepository.flush();

        // Phase 3: add, then flush again (see SeedFeatureWriter).
        for (Map.Entry<Feature, SeedFeature> e : features.entrySet()) {
            writer.addChildren(e.getKey(), e.getValue().uses(), e.getValue().actions(), e.getValue().passives());
            addSelectionChildren(e.getKey(), e.getValue().selection());
        }
        for (Map.Entry<Feature, SeedOption> e : options.entrySet()) {
            writer.addChildren(e.getKey(), e.getValue().uses(), e.getValue().actions(), e.getValue().passives());
        }
        subclassRepository.flush();
        return subclass;
    }

    private void renameCollidingHomebrew(CharacterClass parent, String name, String normalized) {
        for (Subclass homebrew : subclassRepository.findHomebrewByParentAndNormalizedName(parent.getId(), normalized)) {
            Set<String> taken = new HashSet<>();
            subclassRepository.findByParentClass_Id(parent.getId()).stream()
                    .filter(s -> homebrew.getCampaignId().equals(s.getCampaignId()))
                    .forEach(s -> taken.add(s.getName().trim().toLowerCase(Locale.ROOT)));
            String renamed = name + " (Homebrew)";
            for (int n = 2; taken.contains(renamed.toLowerCase(Locale.ROOT)); n++) {
                renamed = name + " (Homebrew " + n + ")";
            }
            log.warn("Homebrew subclass '{}' (id {}, campaign {}) renamed to '{}': the SRD subclass seed adds a "
                    + "global subclass with that name.", homebrew.getName(), homebrew.getId(), homebrew.getCampaignId(), renamed);
            homebrew.setName(renamed);
            subclassRepository.save(homebrew);
        }
    }

    private static Feature findOrCreateFeature(Subclass subclass, String sourceKey) {
        for (Feature f : subclass.getFeatures()) {
            if (sourceKey.equals(f.getSourceKey())) return f;
        }
        Feature feature = new Feature(null, null, 1, null, null, null, new ArrayList<>(), new ArrayList<>());
        feature.setSourceKey(sourceKey);
        subclass.adopt(feature);
        subclass.getFeatures().add(feature);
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
        for (SeedSubclassFile.PickCount row : selection.pickCounts()) {
            feature.getPickCounts().add(new FeaturePickCount(null, feature, row.level(), row.picks()));
        }
        writer.addAllowedValues(feature, selection.allowedValues(), selection.allowedSkills());
    }

    private void replaceBudgets(Subclass subclass, List<Budget> seeds) {
        Map<Integer, ClassSpellBudget> existing = new HashMap<>();
        budgetRepository.findBySubclass_Id(subclass.getId()).forEach(b -> existing.put(b.getClassLevel(), b));
        Set<Integer> seededLevels = new HashSet<>();
        for (Budget seed : seeds) {
            seededLevels.add(seed.level());
            ClassSpellBudget row = existing.get(seed.level());
            if (row == null) {
                row = new ClassSpellBudget(null, subclass.getParentClass(), seed.level(), null, null);
                row.setSubclass(subclass);
            }
            row.setCantripsKnown(seed.cantripsKnown());
            row.setSpellsKnown(seed.spellsKnown());
            budgetRepository.save(row);
        }
        existing.forEach((level, row) -> {
            if (!seededLevels.contains(level)) budgetRepository.delete(row);
        });
        budgetRepository.flush();
    }

    private static void warnAboutUnseeded(Subclass subclass, Set<String> seededKeys) {
        List<Feature> all = new ArrayList<>();
        for (Feature f : subclass.getFeatures()) {
            all.add(f);
            all.addAll(f.getOptions());
        }
        for (Feature f : all) {
            if (f.getSourceKey() == null || !seededKeys.contains(f.getSourceKey())) {
                log.warn("Feature '{}' (id {}) of global subclass '{}' is not in the {} seed file; left untouched.",
                        f.getName(), f.getId(), subclass.getName(), SEED_NAME);
            }
        }
    }
}

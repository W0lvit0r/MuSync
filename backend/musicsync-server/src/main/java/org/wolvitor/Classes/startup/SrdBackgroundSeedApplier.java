package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Entry;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Equipment;
import org.wolvitor.Classes.startup.SeedBackgroundFile.GearItem;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Part;
import org.wolvitor.Classes.startup.SeedBackgroundFile.Selection;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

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

// The transactional collaborator SrdBackgroundSeeder delegates into (same
// two-bean split as the feat seeder, for the same rollback reason).
//
// Contract (Part C1; the feat seeder's, owner ruling S5):
//   - Version-skipped via seed_state ("srd-backgrounds"): skip when the stored
//     version is >= the file's (WARN when newer).
//   - Gear items first: a global catalogue item is matched by exact name and
//     never modified; one that is absent is inserted (GENERAL_ITEM, GEAR,
//     COMMON, not attunable). A homebrew item of the same name is never reused.
//   - Backgrounds matched by source_key, falling back to a global with the same
//     trimmed, case-insensitive name. A new global renames a homebrew background
//     of the same name to "<name> (Homebrew)" once, logged.
//   - Parts are matched by source_key and updated IN PLACE, never recreated or
//     deleted; anything the file no longer has is left and logged at WARN.
//     Replaced children follow SeedFeatureWriter's clear -> flush -> add.
//   - Equipment rows are cleared and re-added on each applied version (plan P5:
//     nothing may point at an equipment row id).
//   - An equipment item that resolves to no global item throws before anything
//     else is written, rolling the whole apply back.
@Component
@Slf4j
public class SrdBackgroundSeedApplier {

    public static final String SEED_NAME = "srd-backgrounds";
    public static final String DEFAULT_RESOURCE_PATH = "seed/srd-backgrounds.json";

    private final BackgroundRepository backgroundRepository;
    private final CatalogItemRepository itemRepository;
    private final SeedFeatureWriter writer;
    private final SeedStateRepository seedStateRepository;
    private final Supplier<Resource> resourceSupplier;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    @Autowired
    public SrdBackgroundSeedApplier(BackgroundRepository backgroundRepository, CatalogItemRepository itemRepository,
                                    SeedFeatureWriter writer, SeedStateRepository seedStateRepository) {
        this(backgroundRepository, itemRepository, writer, seedStateRepository,
                () -> new ClassPathResource(DEFAULT_RESOURCE_PATH));
    }

    // Test hook: point the applier at a small doctored file.
    public SrdBackgroundSeedApplier(BackgroundRepository backgroundRepository, CatalogItemRepository itemRepository,
                                    SeedFeatureWriter writer, SeedStateRepository seedStateRepository,
                                    Supplier<Resource> resourceSupplier) {
        this.backgroundRepository = backgroundRepository;
        this.itemRepository = itemRepository;
        this.writer = writer;
        this.seedStateRepository = seedStateRepository;
        this.resourceSupplier = resourceSupplier;
    }

    @Transactional
    public void apply() {
        SeedBackgroundFile file = readFile();
        SeedState state = seedStateRepository.findById(SEED_NAME).orElse(null);
        if (state != null && state.getVersion() > file.version()) {
            log.warn("SRD background seed file version {} is older than the applied version {} -- skipping.",
                    file.version(), state.getVersion());
            return;
        }
        if (state != null && state.getVersion() == file.version()) {
            log.info("SRD background seed already at version {}; skipping.", file.version());
            return;
        }

        Map<String, CatalogItem> items = new HashMap<>();
        for (GearItem gear : file.gearItems()) {
            items.put(gear.name(), findOrCreateGear(gear));
        }
        // Resolve every equipment name before writing a background.
        for (Entry entry : file.entries()) {
            for (Equipment row : entry.equipment()) {
                for (String name : row.items()) {
                    if (!items.containsKey(name)) items.put(name, globalItem(entry, name));
                }
            }
        }
        for (Entry entry : file.entries()) {
            upsert(entry, items);
        }

        if (state == null) {
            state = new SeedState(SEED_NAME, file.version());
        } else {
            state.setVersion(file.version());
        }
        seedStateRepository.save(state);
    }

    private SeedBackgroundFile readFile() {
        Resource resource = resourceSupplier.get();
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, SeedBackgroundFile.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SRD background seed file: " + resource, e);
        }
    }

    private CatalogItem findOrCreateGear(GearItem gear) {
        return itemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc(gear.name()).orElseGet(() -> {
            CatalogItem item = new CatalogItem(null, gear.name(), null, ItemType.GEAR, Rarity.COMMON, gear.weight());
            item.setValue(gear.value());
            item.setAttunable(false);
            return itemRepository.save(item);
        });
    }

    private CatalogItem globalItem(Entry entry, String name) {
        return itemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc(name)
                .orElseThrow(() -> new IllegalStateException("SRD background seed: '" + entry.sourceKey()
                        + "' starts with '" + name + "', which is not a global catalogue item"));
    }

    private record PendingPart(Feature feature, Part seed) {
    }

    private void upsert(Entry entry, Map<String, CatalogItem> items) {
        String normalized = entry.name().trim().toLowerCase(Locale.ROOT);
        Background background = backgroundRepository.findBySourceKey(entry.sourceKey())
                .or(() -> backgroundRepository.findGlobalByNormalizedName(normalized))
                .orElse(null);
        if (background == null) {
            renameCollidingHomebrew(entry.name(), normalized);
            background = new Background();
        }
        background.setName(entry.name());
        background.setDescription(entry.description());
        background.setGold(entry.gold());
        background.setSourceKey(entry.sourceKey());

        List<PendingPart> parts = new ArrayList<>();
        Set<String> seededKeys = new HashSet<>();
        for (Part seed : entry.parts()) {
            Background owner = background;
            Feature feature = null;
            for (Feature f : background.getFeatures()) {
                if (seed.sourceKey().equals(f.getSourceKey())) feature = f;
            }
            if (feature == null) {
                feature = new Feature(null, null, 1, null, null, null, new ArrayList<>(), new ArrayList<>());
                feature.setSourceKey(seed.sourceKey());
                owner.adopt(feature);
                owner.getFeatures().add(feature);
            }
            seededKeys.add(seed.sourceKey());
            feature.setName(seed.name());
            feature.setDescription(seed.description());
            feature.setLevel(1); // parts have no level (plan P3)
            feature.setKind(seed.kind());
            writer.applyUsesScalars(feature, null);
            applySelectionScalars(feature, seed.selection());
            writer.clearChildren(feature);
            parts.add(new PendingPart(feature, seed));
        }
        for (Feature f : background.getFeatures()) {
            if (f.getSourceKey() == null || !seededKeys.contains(f.getSourceKey())) {
                log.warn("Part '{}' (id {}) of global background '{}' is not in the {} seed file; left untouched.",
                        f.getName(), f.getId(), background.getName(), SEED_NAME);
            }
        }
        background.getEquipment().clear();
        // Persist a NEW background (save() keeps the instances); only flush a
        // loaded one -- save() would MERGE it and phase 3 would add children to
        // stale copies (see SrdFeatSeedApplier).
        if (background.getId() == null) {
            backgroundRepository.save(background);
        }
        backgroundRepository.flush();

        for (PendingPart p : parts) {
            writer.addChildren(p.feature(), null, List.of(), p.seed().passives());
            addSelectionChildren(p.feature(), p.seed().selection());
        }
        int position = 0;
        for (Equipment row : entry.equipment()) {
            BackgroundEquipment equipment = new BackgroundEquipment();
            equipment.setBackground(background);
            equipment.setPosition(position++);
            equipment.setQuantity(row.quantity());
            equipment.setLabel(row.label());
            row.items().forEach(name -> equipment.getItems().add(items.get(name)));
            background.getEquipment().add(equipment);
        }
        backgroundRepository.flush();
    }

    private void applySelectionScalars(Feature feature, Selection s) {
        feature.setSelectionType(s == null ? null : s.type());
        feature.setProficiencyCategory(s == null ? null : s.proficiencyCategory());
        feature.setAbilityPurpose(null);
        feature.setAllowRepeat(false);
        feature.setSpellLevel(null);
        feature.setSpellClass(null);
        feature.setSecondProficiencyCategory(null);
        feature.setGrantsSavingThrow(false);
        writer.applySpellChoice(feature, false, false, null, null, null);
    }

    // One pick-count row at level 1, as feats, and the allowed values.
    private void addSelectionChildren(Feature feature, Selection selection) {
        if (selection == null) return;
        feature.getPickCounts().add(new FeaturePickCount(null, feature, 1, selection.picks()));
        writer.addAllowedValues(feature, selection.allowedValues(), List.of());
    }

    // S5 applied to backgrounds. Only for a brand-new global: an existing
    // global already owns the name.
    private void renameCollidingHomebrew(String name, String normalized) {
        for (Background homebrew : backgroundRepository.findHomebrewByNormalizedName(normalized)) {
            Set<String> taken = new HashSet<>();
            backgroundRepository.findByCampaignIdOrderByIdAsc(homebrew.getCampaignId())
                    .forEach(b -> taken.add(b.getName().trim().toLowerCase(Locale.ROOT)));
            String renamed = name + " (Homebrew)";
            for (int n = 2; taken.contains(renamed.toLowerCase(Locale.ROOT)); n++) {
                renamed = name + " (Homebrew " + n + ")";
            }
            log.warn("Homebrew background '{}' (id {}, campaign {}) renamed to '{}': the SRD background seed adds a "
                    + "global background with that name.", homebrew.getName(), homebrew.getId(),
                    homebrew.getCampaignId(), renamed);
            homebrew.setName(renamed);
            backgroundRepository.save(homebrew);
        }
    }
}

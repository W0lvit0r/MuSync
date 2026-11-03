package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SeedState;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.SeedStateRepository;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

// SrdBackgroundSeedApplier against real, Flyway-migrated Postgres (Part C1).
// Builds its applier with `new`, inside @DataJpaTest's per-method transaction.
// A context of its own (the TestPropertySource differs from the shared base),
// so its Hikari pool is capped like the other extra contexts.
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class SrdBackgroundSeederTest extends PostgresMigrationTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // Seed version 2: Acolyte and the 12 PHB backgrounds, in file order.
    private static final List<String> ALL_KEYS = List.of("acolyte", "charlatan", "criminal", "entertainer",
            "folk-hero", "guild-artisan", "hermit", "noble", "outlander", "sage", "sailor", "soldier", "urchin");

    private static final List<String> GEAR_ITEMS = List.of("Prayer Book", "Prayer Wheel", "Incense", "Vestments",
            "Bottles of Colored Liquid (10)", "Dice Set, Weighted", "Playing Card Set, Marked", "Favor of an Admirer",
            "Letter of Introduction", "Scroll of Pedigree", "Trophy", "Small Knife", "Letter from a Dead Colleague",
            "Lucky Charm", "Insignia of Rank", "City Map", "Pet Mouse", "Token from Parents");

    @Autowired
    private BackgroundRepository backgroundRepository;
    @Autowired
    private CatalogItemRepository itemRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private SeedStateRepository seedStateRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    private static int realFileVersion() {
        try (var in = new ClassPathResource("seed/srd-backgrounds.json").getInputStream()) {
            return MAPPER.readTree(in).get("version").asInt();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void seedPrerequisites() {
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
    }

    private SrdBackgroundSeedApplier applier() {
        return new SrdBackgroundSeedApplier(backgroundRepository, itemRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository), seedStateRepository);
    }

    private SrdBackgroundSeedApplier applier(Supplier<Resource> file) {
        return new SrdBackgroundSeedApplier(backgroundRepository, itemRepository,
                new SeedFeatureWriter(skillDefinitionRepository, spellRepository), seedStateRepository, file);
    }

    // ANALYZE after the flush, as the feat seeder test: rows inserted in the
    // test's uncommitted transaction leave the planner thinking tables are empty.
    private void flushAndClear() {
        entityManager.flush();
        entityManager.createNativeQuery("ANALYZE").executeUpdate();
        entityManager.clear();
    }

    private Background acolyte() {
        return background("acolyte");
    }

    private Background background(String sourceKey) {
        return backgroundRepository.findBySourceKey(sourceKey).orElseThrow();
    }

    private void forceReapply() {
        SeedState state = seedStateRepository.findById(SrdBackgroundSeedApplier.SEED_NAME).orElseThrow();
        state.setVersion(0);
        seedStateRepository.save(state);
        flushAndClear();
    }

    private long globalItemCount() {
        return jdbc.queryForObject("SELECT count(*) FROM catalog_items WHERE campaign_id IS NULL", Long.class);
    }

    private long itemsNamed(String name) {
        return jdbc.queryForObject("SELECT count(*) FROM catalog_items WHERE name = ?", Long.class, name);
    }

    private Map<String, Long> featureIds() {
        return acolyte().getFeatures().stream().collect(Collectors.toMap(Feature::getSourceKey, Feature::getId));
    }

    private static Supplier<Resource> doctoredFile(java.util.function.Consumer<ObjectNode> edit) {
        try (var in = new ClassPathResource("seed/srd-backgrounds.json").getInputStream()) {
            ObjectNode root = (ObjectNode) MAPPER.readTree(in);
            edit.accept(root);
            byte[] bytes = MAPPER.writeValueAsBytes(root);
            return () -> new ByteArrayResource(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void appliesTheRealFile() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        assertThat(seedStateRepository.findById(SrdBackgroundSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(realFileVersion());
        assertThat(realFileVersion()).isEqualTo(2);
        assertThat(backgroundRepository.findByCampaignIdIsNullOrderByIdAsc()).extracting(Background::getSourceKey)
                .containsExactly(ALL_KEYS.toArray(String[]::new));
        Background acolyte = acolyte();
        assertThat(acolyte.getName()).isEqualTo("Acolyte");
        assertThat(acolyte.getCampaignId()).isNull();
        assertThat(acolyte.getGold()).isEqualTo(15);
        assertThat(acolyte.getDescription()).startsWith("You have spent your life");

        List<Feature> parts = acolyte.getFeatures();
        assertThat(parts).extracting(Feature::getSourceKey).containsExactly("acolyte.skill-proficiencies",
                "acolyte.languages", "acolyte.shelter-of-the-faithful");
        assertThat(parts).extracting(Feature::getKind).containsExactly(FeatureKind.GRANTED, FeatureKind.CHOICE,
                FeatureKind.GRANTED);
        assertThat(parts).allSatisfy(f -> assertThat(f.getLevel()).isEqualTo(1));
        assertThat(parts.get(0).getPassives()).hasSize(1);
        Feature languages = parts.get(1);
        assertThat(languages.getSelectionType()).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(languages.getProficiencyCategory()).isEqualTo(ProficiencyCategory.LANGUAGE);
        assertThat(languages.getPickCounts()).singleElement().satisfies(r -> {
            assertThat(r.getLevel()).isEqualTo(1);
            assertThat(r.getPicks()).isEqualTo(2);
        });
        assertThat(languages.getAllowedValues()).isEmpty();

        assertThat(acolyte.getEquipment()).extracting(BackgroundEquipment::getPosition).containsExactly(0, 1, 2, 3, 4, 5);
        assertThat(acolyte.getEquipment()).extracting(q -> q.getQuantity() + " " + q.getItems().stream()
                .map(CatalogItem::getName).toList()).containsExactly(
                "1 [Holy Symbol]", "1 [Prayer Book, Prayer Wheel]", "5 [Incense]", "1 [Vestments]",
                "1 [Clothes, Common]", "1 [Pouch]");
        assertThat(acolyte.getEquipment().get(1).getLabel()).isEqualTo("a prayer book or prayer wheel");
        assertThat(acolyte.getEquipment()).flatExtracting(BackgroundEquipment::getItems)
                .allSatisfy(i -> assertThat(i.getCampaignId()).isNull());
    }

    // Soldier: the vehicles grant (J1) and the four-set gaming choice (J2);
    // Hermit and Noble pin their gold and equipment.
    @Test
    void storesThePhbBackgrounds() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        Background soldier = background("soldier");
        assertThat(soldier.getGold()).isEqualTo(10);
        assertThat(soldier.getFeatures()).extracting(Feature::getSourceKey).containsExactly(
                "soldier.skill-proficiencies", "soldier.tool-proficiencies", "soldier.gaming-set",
                "soldier.military-rank");
        Feature tools = soldier.getFeatures().get(1);
        assertThat(tools.getKind()).isEqualTo(FeatureKind.GRANTED);
        assertThat(tools.getPassives()).singleElement().satisfies(p ->
                assertThat(p.getProficiencyEffects()).extracting(g -> g.getCategory() + " " + g.getValue())
                        .containsExactly("TOOL VEHICLES_LAND"));
        Feature gamingSet = soldier.getFeatures().get(2);
        assertThat(gamingSet.getProficiencyCategory()).isEqualTo(ProficiencyCategory.TOOL);
        assertThat(gamingSet.getAllowedValues()).extracting(v -> v.getProficiencyValue())
                .containsExactlyInAnyOrder("DICE_SET", "DRAGONCHESS_SET", "PLAYING_CARD_SET", "THREE_DRAGON_ANTE_SET");

        Background hermit = background("hermit");
        assertThat(hermit.getGold()).isEqualTo(5);
        assertThat(hermit.getEquipment()).flatExtracting(BackgroundEquipment::getItems).extracting(CatalogItem::getName)
                .containsExactly("Case, Map or Scroll", "Blanket", "Clothes, Common", "Herbalism Kit");

        Background noble = background("noble");
        assertThat(noble.getGold()).isEqualTo(25);
        assertThat(noble.getEquipment()).flatExtracting(BackgroundEquipment::getItems).extracting(CatalogItem::getName)
                .containsExactly("Clothes, Fine", "Signet Ring", "Scroll of Pedigree", "Pouch");
        assertThat(noble.getEquipment().get(3).getLabel()).isEqualTo("a purse");
    }

    // An authored background's tool choice ("one type of gaming set") carries
    // allowed values; a reapply replaces them instead of adding duplicates.
    @Test
    void toolChoiceAllowedValuesAreStored() {
        seedPrerequisites();
        Supplier<Resource> doctored = doctoredFile(root -> {
            ArrayNode parts = (ArrayNode) root.get("entries").get(0).get("parts");
            ObjectNode part = parts.addObject();
            part.put("sourceKey", "acolyte.gaming-set");
            part.put("name", "Gaming Set");
            part.put("kind", "CHOICE");
            part.put("description", "One type of gaming set");
            ObjectNode selection = part.putObject("selection");
            selection.put("type", "PROFICIENCY");
            selection.put("proficiencyCategory", "TOOL");
            selection.put("picks", 1);
            selection.putArray("allowedValues").add("DICE_SET").add("PLAYING_CARD_SET");
            part.putArray("passives");
            part.putNull("curationNote");
        });
        applier(doctored).apply();
        flushAndClear();
        forceReapply();
        applier(doctored).apply();
        flushAndClear();

        Feature choice = acolyte().getFeatures().stream()
                .filter(f -> "acolyte.gaming-set".equals(f.getSourceKey())).findFirst().orElseThrow();
        assertThat(choice.getSelectionType()).isEqualTo(SelectionType.PROFICIENCY);
        assertThat(choice.getProficiencyCategory()).isEqualTo(ProficiencyCategory.TOOL);
        assertThat(choice.getPickCounts()).singleElement().satisfies(r -> assertThat(r.getPicks()).isEqualTo(1));
        assertThat(choice.getAllowedValues()).extracting(v -> v.getProficiencyValue())
                .containsExactlyInAnyOrder("DICE_SET", "PLAYING_CARD_SET");
        assertThat(choice.getAllowedValues()).allSatisfy(v -> assertThat(v.getSkillDefinition()).isNull());
    }

    @Test
    void gearItemsAreGlobalGeneralItems() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();

        for (String name : GEAR_ITEMS) {
            CatalogItem item = itemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc(name).orElseThrow();
            assertThat(item.getCategory()).as(name).isEqualTo(ItemCategory.GENERAL_ITEM);
            assertThat(item.getItemType()).as(name).isEqualTo(ItemType.GEAR);
            assertThat(item.getRarity()).as(name).isEqualTo(Rarity.COMMON);
            assertThat(item.isAttunable()).as(name).isFalse();
            assertThat(item.getCampaignId()).as(name).isNull();
            assertThat(item.getWeight()).as(name).isNull();
            assertThat(item.getValue()).as(name).isNull();
            assertThat(itemsNamed(name)).as(name).isEqualTo(1);
        }
    }

    @Test
    void unknownEquipmentItemFailsNamingIt() {
        seedPrerequisites();
        Supplier<Resource> doctored = doctoredFile(root -> {
            ArrayNode items = (ArrayNode) root.get("entries").get(0).get("equipment").get(0).get("items");
            items.removeAll();
            items.add("Philosopher's Stone");
        });

        assertThatThrownBy(() -> applier(doctored).apply())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Philosopher's Stone");

        // Nothing was written before the failure, and the version is not bumped.
        assertThat(seedStateRepository.findById(SrdBackgroundSeedApplier.SEED_NAME)).isEmpty();
        assertThat(backgroundRepository.findBySourceKey("acolyte")).isEmpty();
        assertThat(backgroundRepository.findByCampaignIdIsNullOrderByIdAsc()).isEmpty();
    }

    @Test
    void reapplyKeepsIdsAndAddsNoItems() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Map<String, Long> idsBefore = featureIds();
        long backgroundId = acolyte().getId();
        long itemsBefore = globalItemCount();
        forceReapply();

        assertThatCode(() -> applier().apply()).doesNotThrowAnyException();
        flushAndClear();

        assertThat(featureIds()).isEqualTo(idsBefore);
        assertThat(acolyte().getId()).isEqualTo(backgroundId);
        assertThat(globalItemCount()).isEqualTo(itemsBefore);
        assertThat(acolyte().getEquipment()).hasSize(6);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM background_equipment WHERE background_id = ?",
                Long.class, backgroundId)).isEqualTo(6);
        assertThat(acolyte().getFeatures().get(1).getPickCounts()).hasSize(1);
        assertThat(backgroundRepository.findByCampaignIdIsNullOrderByIdAsc()).hasSize(ALL_KEYS.size());
        assertThat(background("soldier").getFeatures().get(2).getAllowedValues()).hasSize(4);
    }

    @Test
    void existingGlobalItemOfTheNameIsReused() {
        seedPrerequisites();
        CatalogItem incense = new CatalogItem(null, "Incense", "already here", ItemType.GEAR, Rarity.COMMON, 0.1);
        itemRepository.save(incense);
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(itemsNamed("Incense")).isEqualTo(1);
        CatalogItem reloaded = itemRepository.findById(incense.getId()).orElseThrow();
        assertThat(reloaded.getDescription()).isEqualTo("already here");
        assertThat(reloaded.getWeight()).isEqualTo(0.1);
        assertThat(acolyte().getEquipment().get(2).getItems()).singleElement()
                .satisfies(i -> assertThat(i.getId()).isEqualTo(incense.getId()));
    }

    @Test
    void homebrewItemOfTheSameNameIsNotReused() {
        seedPrerequisites();
        CatalogItem homebrew = new CatalogItem(null, "Vestments", "campaign robes", ItemType.GEAR, Rarity.COMMON, 9.0);
        homebrew.setCampaignId(42L);
        itemRepository.save(homebrew);
        flushAndClear();

        applier().apply();
        flushAndClear();

        CatalogItem untouched = itemRepository.findById(homebrew.getId()).orElseThrow();
        assertThat(untouched.getCampaignId()).isEqualTo(42L);
        assertThat(untouched.getDescription()).isEqualTo("campaign robes");
        assertThat(untouched.getWeight()).isEqualTo(9.0);
        CatalogItem global = itemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc("Vestments").orElseThrow();
        assertThat(global.getId()).isNotEqualTo(homebrew.getId());
        assertThat(acolyte().getEquipment().get(3).getItems()).singleElement()
                .satisfies(i -> assertThat(i.getId()).isEqualTo(global.getId()));
        assertThat(itemsNamed("Vestments")).isEqualTo(2);
    }

    // Owner ruling S5 as for feats: a homebrew background with a new global's
    // name is renamed once; its owner and other fields are untouched.
    @Test
    void collidingHomebrewBackgroundIsRenamed() {
        seedPrerequisites();
        Background homebrew = homebrew(42L, "Acolyte", 3);
        // Another homebrew in the campaign already holds the first rename.
        Background taken = homebrew(42L, "Acolyte (Homebrew)", 4);
        flushAndClear();

        applier().apply();
        flushAndClear();

        Background renamed = backgroundRepository.findById(homebrew.getId()).orElseThrow();
        assertThat(renamed.getName()).isEqualTo("Acolyte (Homebrew 2)");
        assertThat(renamed.getCampaignId()).isEqualTo(42L);
        assertThat(renamed.getGold()).isEqualTo(3);
        assertThat(backgroundRepository.findById(taken.getId()).orElseThrow().getName()).isEqualTo("Acolyte (Homebrew)");
        assertThat(acolyte().getName()).isEqualTo("Acolyte");
        assertThat(acolyte().getCampaignId()).isNull();
    }

    @Test
    void homebrewBackgroundsAreUntouched() {
        seedPrerequisites();
        Background other = homebrew(42L, "Lucky Sock", 7);
        other.setDescription("mine");
        backgroundRepository.save(other);
        flushAndClear();

        applier().apply();
        forceReapply();
        applier().apply();
        flushAndClear();

        Background reloaded = backgroundRepository.findById(other.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Lucky Sock");
        assertThat(reloaded.getDescription()).isEqualTo("mine");
        assertThat(reloaded.getGold()).isEqualTo(7);
        assertThat(reloaded.getCampaignId()).isEqualTo(42L);
        assertThat(reloaded.getSourceKey()).isNull();
    }

    @Test
    void theSameVersionIsSkipped() {
        seedPrerequisites();
        applier().apply();
        flushAndClear();
        Background acolyte = acolyte();
        acolyte.setDescription("edited after seeding");
        backgroundRepository.save(acolyte);
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(acolyte().getDescription()).isEqualTo("edited after seeding");
    }

    @Test
    void seedStateAheadIsNeverMovedBack() {
        seedPrerequisites();
        seedStateRepository.save(new SeedState(SrdBackgroundSeedApplier.SEED_NAME, 99));
        flushAndClear();

        applier().apply();
        flushAndClear();

        assertThat(backgroundRepository.findBySourceKey("acolyte")).isEmpty();
        assertThat(seedStateRepository.findById(SrdBackgroundSeedApplier.SEED_NAME).orElseThrow().getVersion())
                .isEqualTo(99);
    }

    @Test
    void listenerCatchesAndDoesNotRethrow() {
        SrdBackgroundSeedApplier failing = Mockito.mock(SrdBackgroundSeedApplier.class);
        doThrow(new RuntimeException("doctored failure")).when(failing).apply();
        SrdBackgroundSeeder seeder = new SrdBackgroundSeeder(failing);

        assertThatCode(seeder::onStartup).doesNotThrowAnyException();

        verify(failing).apply();
    }

    private Background homebrew(Long campaignId, String name, int gold) {
        Background b = new Background();
        b.setCampaignId(campaignId);
        b.setName(name);
        b.setGold(gold);
        return backgroundRepository.save(b);
    }
}

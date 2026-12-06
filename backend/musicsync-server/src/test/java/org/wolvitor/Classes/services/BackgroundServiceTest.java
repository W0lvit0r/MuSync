package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Backgrounds.BackgroundDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundEquipmentDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundEquipmentRequestDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundItemDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundRequestDTO;
import org.wolvitor.dtos.Backgrounds.BackgroundSummaryDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ItemCategory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// BackgroundService: the DM background routes (Part C1 Task 2) on
// BackgroundCatalog's visibility and name rules.
@DataJpaTest
@Import({BackgroundService.class, BackgroundCatalog.class, FeatureTreeOperations.class, ActionPassiveRules.class,
        SubclassCatalog.class, FeatPickRules.class, org.wolvitor.Spells.services.ClassSpellLists.class,
        PickedPartGuards.class})
class BackgroundServiceTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private BackgroundService service;
    @Autowired private BackgroundRepository backgroundRepository;
    @Autowired private FeatureRepository featureRepository;

    private User dm;
    private Campaign campaign;
    private Campaign otherCampaign;

    @BeforeEach
    void seedCampaigns() {
        dm = entityManager.persist(new User(null, "DM", "dm@background-service.invalid",
                null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Background Service Campaign", "code-bg-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Background Service Campaign", false)));
        User otherDm = entityManager.persist(new User(null, "Other DM", "other-dm@background-service.invalid",
                null, null, true, null, null));
        otherCampaign = entityManager.persist(new Campaign("Other Background Campaign", "code-bg-2",
                new ArrayList<>(List.of(otherDm)), otherDm, Collections.emptyList(),
                new SettingsEntity(null, "Other Background Campaign", false)));
    }

    private Background persistBackground(Long campaignId, String name) {
        Background background = new Background();
        background.setCampaignId(campaignId);
        background.setName(name);
        entityManager.persist(background);
        entityManager.flush();
        return background;
    }

    private CatalogItem persistItem(Long campaignId, String name, ItemCategory category) {
        CatalogItem item = new CatalogItem();
        item.setName(name);
        item.setCampaignId(campaignId);
        item.setCategory(category);
        entityManager.persist(item);
        entityManager.flush();
        return item;
    }

    private CatalogItem persistItem(Long campaignId, String name) {
        return persistItem(campaignId, name, ItemCategory.GENERAL_ITEM);
    }

    private static BackgroundRequestDTO request(String name, Integer gold,
                                                List<BackgroundEquipmentRequestDTO> equipment) {
        BackgroundRequestDTO request = new BackgroundRequestDTO();
        request.setName(name);
        request.setGold(gold);
        request.setEquipment(equipment);
        return request;
    }

    private static BackgroundEquipmentRequestDTO row(Integer quantity, String label, Long... itemIds) {
        BackgroundEquipmentRequestDTO row = new BackgroundEquipmentRequestDTO();
        row.setQuantity(quantity);
        row.setLabel(label);
        row.setItemIds(List.of(itemIds));
        return row;
    }

    private static String message(ResponseEntity<?> response) {
        return ((Map<?, ?>) response.getBody()).get("message").toString();
    }

    private ResponseEntity<?> put(Background background, BackgroundRequestDTO request) {
        return service.updateBackground(campaign.getId(), dm.getId(), background.getId(), request);
    }

    private static FeatureRequestDTO part(FeatureKind kind, String name) {
        FeatureRequestDTO request = new FeatureRequestDTO(null, "d", null, null);
        request.setKind(kind);
        request.setName(name);
        if (kind == FeatureKind.CHOICE) {
            request.setPickCounts(List.of(new PickCountRowDTO(1, 1)));
        }
        return request;
    }

    // --- reading ---

    @Test
    @SuppressWarnings("unchecked")
    void listShowsGlobalsThenTheCampaignsOwn() {
        Background own = persistBackground(campaign.getId(), "Zeta Own");
        persistBackground(otherCampaign.getId(), "Other Campaign's");
        Background global = persistBackground(null, "Acolyte");

        ResponseEntity<?> response = service.listBackgrounds(campaign.getId(), dm.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<BackgroundSummaryDTO> summaries = (List<BackgroundSummaryDTO>) response.getBody();
        assertThat(summaries).extracting(BackgroundSummaryDTO::getId).containsExactly(global.getId(), own.getId());
        assertThat(summaries).extracting(BackgroundSummaryDTO::isGlobal).containsExactly(true, false);
        assertThat(summaries).extracting(BackgroundSummaryDTO::getName).containsExactly("Acolyte", "Zeta Own");
    }

    @Test
    void getReturnsAGlobalAndTheCampaignsOwnWithTheirFullShape() {
        Background global = persistBackground(null, "Acolyte");
        global.setGold(15);
        entityManager.flush();

        ResponseEntity<?> response = service.getBackground(campaign.getId(), dm.getId(), global.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        BackgroundDTO dto = (BackgroundDTO) response.getBody();
        assertThat(dto.isGlobal()).isTrue();
        assertThat(dto.getCampaignId()).isNull();
        assertThat(dto.getGold()).isEqualTo(15);
        assertThat(dto.getFeatures()).isEmpty();
        assertThat(dto.getEquipment()).isEmpty();
    }

    @Test
    void otherCampaignsBackgroundIs404() {
        Background foreign = persistBackground(otherCampaign.getId(), "Foreign");

        assertThat(service.getBackground(campaign.getId(), dm.getId(), foreign.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(put(foreign, request("Foreign", 0, List.of())).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteBackground(campaign.getId(), dm.getId(), foreign.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.addFeature(campaign.getId(), dm.getId(), foreign.getId(),
                part(FeatureKind.GRANTED, "X")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void globalIsReadOnly() {
        Background global = persistBackground(null, "Acolyte");

        assertThat(put(global, request("Acolyte", 0, List.of())).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteBackground(campaign.getId(), dm.getId(), global.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.addFeature(campaign.getId(), dm.getId(), global.getId(),
                part(FeatureKind.GRANTED, "X")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.editFeature(campaign.getId(), dm.getId(), global.getId(), 1L,
                part(FeatureKind.GRANTED, "X")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.removeFeature(campaign.getId(), dm.getId(), global.getId(), 1L).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(backgroundRepository.findById(global.getId())).isPresent();
    }

    @Test
    void nonDmIs403() {
        Background own = persistBackground(campaign.getId(), "Own");
        Long stranger = 999_999L;

        assertThat(service.listBackgrounds(campaign.getId(), stranger).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.getBackground(campaign.getId(), stranger, own.getId()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.createBackground(campaign.getId(), stranger, request("X", 0, List.of()))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.updateBackground(campaign.getId(), stranger, own.getId(), request("X", 0, List.of()))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.deleteBackground(campaign.getId(), stranger, own.getId()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.addFeature(campaign.getId(), stranger, own.getId(), part(FeatureKind.GRANTED, "X"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(message(service.listBackgrounds(campaign.getId(), stranger)))
                .isEqualTo("only the campaign's DM can access DM-Space");
    }

    // --- create and the name rule ---

    @Test
    void createDefaultsGoldAndEquipment() {
        ResponseEntity<?> response = service.createBackground(campaign.getId(), dm.getId(),
                request("  Hermit (Nox) ", null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        BackgroundDTO dto = (BackgroundDTO) response.getBody();
        assertThat(dto.getName()).isEqualTo("Hermit (Nox)");
        assertThat(dto.isGlobal()).isFalse();
        assertThat(dto.getCampaignId()).isEqualTo(campaign.getId());
        assertThat(dto.getGold()).isZero();
        assertThat(dto.getEquipment()).isEmpty();
        assertThat(dto.getFeatures()).isEmpty();
    }

    @Test
    void createRequiresAName() {
        ResponseEntity<?> blank = service.createBackground(campaign.getId(), dm.getId(), request("  ", 0, List.of()));
        ResponseEntity<?> missing = service.createBackground(campaign.getId(), dm.getId(), request(null, 0, List.of()));
        ResponseEntity<?> tooLong = service.createBackground(campaign.getId(), dm.getId(),
                request("x".repeat(121), 0, List.of()));

        assertThat(blank.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(blank)).isEqualTo("name is required");
        assertThat(message(missing)).isEqualTo("name is required");
        assertThat(message(tooLong)).isEqualTo("name must be at most 120 characters");
    }

    @Test
    void putRequiresGoldAndEquipment() {
        Background own = persistBackground(campaign.getId(), "Own");

        ResponseEntity<?> noGold = put(own, request("Own", null, List.of()));
        ResponseEntity<?> noEquipment = put(own, request("Own", 5, null));

        assertThat(noGold.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(noGold)).isEqualTo("gold and equipment are required");
        assertThat(noEquipment.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(noEquipment)).isEqualTo("gold and equipment are required");
    }

    @Test
    void nameClashIs409() {
        persistBackground(null, "Acolyte");
        persistBackground(campaign.getId(), "Hermit (Nox)");
        persistBackground(otherCampaign.getId(), "Sage (Nox)");
        Background own = persistBackground(campaign.getId(), "Own");

        ResponseEntity<?> againstGlobal = service.createBackground(campaign.getId(), dm.getId(),
                request(" acolyte ", 0, List.of()));
        ResponseEntity<?> againstOwn = service.createBackground(campaign.getId(), dm.getId(),
                request("HERMIT (nox)", 0, List.of()));
        ResponseEntity<?> renameAgainstGlobal = put(own, request("Acolyte", 0, List.of()));
        ResponseEntity<?> otherCampaignsNameIsFree = service.createBackground(campaign.getId(), dm.getId(),
                request("Sage (Nox)", 0, List.of()));
        ResponseEntity<?> keepingItsOwnName = put(own, request("Own", 3, List.of()));

        assertThat(againstGlobal.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(againstGlobal))
                .isEqualTo("Acolyte is an SRD background; use a different name, e.g. 'Acolyte (Homebrew)'");
        assertThat(againstOwn.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(againstOwn)).isEqualTo("a background named 'HERMIT (nox)' already exists in this campaign");
        assertThat(renameAgainstGlobal.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(otherCampaignsNameIsFree.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(keepingItsOwnName.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // --- equipment ---

    @Test
    void equipmentIsValidated() {
        Background own = persistBackground(campaign.getId(), "Own");
        CatalogItem rope = persistItem(null, "Rope");
        CatalogItem foreign = persistItem(otherCampaign.getId(), "Foreign Lamp");

        BackgroundEquipmentRequestDTO noItems = row(1, null);
        BackgroundEquipmentRequestDTO nullItems = new BackgroundEquipmentRequestDTO();
        nullItems.setQuantity(1);
        BackgroundEquipmentRequestDTO zero = row(0, null, rope.getId());
        BackgroundEquipmentRequestDTO negative = row(-2, null, rope.getId());
        BackgroundEquipmentRequestDTO foreignItem = row(1, null, foreign.getId());
        BackgroundEquipmentRequestDTO unknownItem = row(1, null, 987_654L);
        BackgroundEquipmentRequestDTO nullId = new BackgroundEquipmentRequestDTO();
        nullId.setItemIds(java.util.Arrays.asList(rope.getId(), null));
        BackgroundEquipmentRequestDTO twice = row(1, null, rope.getId(), rope.getId());

        assertProblem(own, request("Own", 0, List.of(noItems)), "an equipment row needs at least one item");
        assertProblem(own, request("Own", 0, List.of(nullItems)), "an equipment row needs at least one item");
        assertProblem(own, request("Own", 0, List.of(zero)), "quantity must be at least 1");
        assertProblem(own, request("Own", 0, List.of(negative)), "quantity must be at least 1");
        assertProblem(own, request("Own", -1, List.of()), "gold can't be negative");
        assertProblem(own, request("Own", 0, List.of(foreignItem)), "Unknown item.");
        assertProblem(own, request("Own", 0, List.of(unknownItem)), "Unknown item.");
        assertProblem(own, request("Own", 0, List.of(nullId)), "Unknown item.");
        assertProblem(own, request("Own", 0, List.of(twice)), "an item is listed twice in one equipment row");
        assertProblem(own, request("Own", 0, java.util.Arrays.asList(row(1, null, rope.getId()), null)),
                "an equipment row needs at least one item");

        // The same checks guard create.
        ResponseEntity<?> created = service.createBackground(campaign.getId(), dm.getId(),
                request("Fresh", -5, List.of()));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(created)).isEqualTo("gold can't be negative");
        assertThat(backgroundRepository.findByCampaignIdOrderByIdAsc(campaign.getId()))
                .extracting(Background::getName).containsExactly("Own");
    }

    private void assertProblem(Background background, BackgroundRequestDTO request, String expected) {
        ResponseEntity<?> response = put(background, request);
        assertThat(response.getStatusCode()).as(expected).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo(expected);
    }

    @Test
    void rejectedPutChangesNothing() {
        CatalogItem rope = persistItem(null, "Rope");
        CatalogItem lamp = persistItem(null, "Lamp");
        BackgroundDTO stored = (BackgroundDTO) service.createBackground(campaign.getId(), dm.getId(),
                request("Original", 12, List.of(row(2, "Tools", rope.getId()), row(1, null, lamp.getId()))))
                .getBody();
        entityManager.flush();
        entityManager.clear();
        Background background = backgroundRepository.findById(stored.getId()).orElseThrow();

        BackgroundRequestDTO bad = request("Renamed", 99, List.of(row(1, "Other", lamp.getId()),
                row(0, null, rope.getId())));
        bad.setDescription("changed");
        ResponseEntity<?> response = put(background, bad);
        entityManager.flush();
        entityManager.clear();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Background after = backgroundRepository.findById(stored.getId()).orElseThrow();
        assertThat(after.getName()).isEqualTo("Original");
        assertThat(after.getDescription()).isNull();
        assertThat(after.getGold()).isEqualTo(12);
        assertThat(after.getEquipment()).hasSize(2);
        assertThat(after.getEquipment()).extracting(BackgroundEquipment::getLabel).containsExactly("Tools", null);
        assertThat(after.getEquipment().get(0).getQuantity()).isEqualTo(2);
        assertThat(after.getEquipment().get(0).getItems()).extracting(CatalogItem::getId)
                .containsExactly(rope.getId());
    }

    @Test
    void equipmentRoundTrips() {
        CatalogItem rope = persistItem(null, "Rope");
        CatalogItem sword = persistItem(null, "Shortsword", ItemCategory.WEAPON);
        CatalogItem mail = persistItem(campaign.getId(), "Chain Mail (Nox)", ItemCategory.ARMOR);
        CatalogItem dagger = persistItem(null, "Dagger", ItemCategory.WEAPON);

        ResponseEntity<?> response = service.createBackground(campaign.getId(), dm.getId(),
                request("Soldier (Nox)", 10, List.of(
                        row(1, "  A weapon of your choice ", sword.getId(), dagger.getId()),
                        row(3, null, rope.getId()),
                        row(1, "Armor", mail.getId()))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        BackgroundDTO created = (BackgroundDTO) response.getBody();
        entityManager.flush();
        entityManager.clear();
        BackgroundDTO read = (BackgroundDTO) service.getBackground(campaign.getId(), dm.getId(), created.getId())
                .getBody();
        for (BackgroundDTO dto : List.of(created, read)) {
            assertThat(dto.getEquipment()).extracting(BackgroundEquipmentDTO::getId).doesNotContainNull();
            assertThat(dto.getGold()).isEqualTo(10);
            assertThat(dto.getEquipment()).extracting(BackgroundEquipmentDTO::getLabel)
                    .containsExactly("A weapon of your choice", null, "Armor");
            assertThat(dto.getEquipment()).extracting(BackgroundEquipmentDTO::getQuantity).containsExactly(1, 3, 1);
            assertThat(dto.getEquipment().get(0).getItems()).extracting(BackgroundItemDTO::getName)
                    .containsExactly("Shortsword", "Dagger");
            assertThat(dto.getEquipment().get(0).getItems()).extracting(BackgroundItemDTO::getId)
                    .containsExactly(sword.getId(), dagger.getId());
            assertThat(dto.getEquipment().get(2).getItems()).extracting(BackgroundItemDTO::getName)
                    .containsExactly("Chain Mail (Nox)");
        }
    }

    @Test
    void aPutReplacesTheEquipmentListInTheSentOrder() {
        CatalogItem rope = persistItem(null, "Rope");
        CatalogItem lamp = persistItem(null, "Lamp");
        BackgroundDTO created = (BackgroundDTO) service.createBackground(campaign.getId(), dm.getId(),
                request("Own", 5, List.of(row(1, "A", rope.getId()), row(1, "B", lamp.getId())))).getBody();
        Background background = backgroundRepository.findById(created.getId()).orElseThrow();

        ResponseEntity<?> response = put(background, request("Own", 7,
                List.of(row(4, "B first", lamp.getId()), row(1, "A second", rope.getId(), lamp.getId()))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((BackgroundDTO) response.getBody()).getEquipment())
                .extracting(BackgroundEquipmentDTO::getId).doesNotContainNull();
        entityManager.flush();
        entityManager.clear();
        BackgroundDTO read = (BackgroundDTO) service.getBackground(campaign.getId(), dm.getId(), created.getId())
                .getBody();
        assertThat(read.getGold()).isEqualTo(7);
        assertThat(read.getEquipment()).extracting(BackgroundEquipmentDTO::getLabel)
                .containsExactly("B first", "A second");
        assertThat(read.getEquipment().get(1).getItems()).hasSize(2);

        ResponseEntity<?> emptied = put(background, request("Own", 7, List.of()));
        entityManager.flush();
        entityManager.clear();
        assertThat(emptied.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((BackgroundDTO) service.getBackground(campaign.getId(), dm.getId(), created.getId()).getBody())
                .getEquipment()).isEmpty();
    }

    // --- the feature tree ---

    @Test
    void partsAreStoredAtLevelOne() {
        Background own = persistBackground(campaign.getId(), "Own");
        FeatureRequestDTO request = part(FeatureKind.GRANTED, "Shelter of the Faithful");
        request.setLevel(7);

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), own.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        BackgroundDTO dto = (BackgroundDTO) response.getBody();
        assertThat(dto.getFeatures()).hasSize(1);
        assertThat(dto.getFeatures().get(0).getName()).isEqualTo("Shelter of the Faithful");
        assertThat(dto.getFeatures().get(0).getLevel()).isEqualTo(1);

        Long featureId = dto.getFeatures().get(0).getId();
        FeatureRequestDTO edit = part(FeatureKind.GRANTED, "Shelter");
        edit.setLevel(9);
        BackgroundDTO edited = (BackgroundDTO) service.editFeature(campaign.getId(), dm.getId(), own.getId(),
                featureId, edit).getBody();
        assertThat(edited.getFeatures().get(0).getName()).isEqualTo("Shelter");
        assertThat(edited.getFeatures().get(0).getLevel()).isEqualTo(1);
    }

    @Test
    void aTreeWriteWithoutABodyIsRejected() {
        Background own = persistBackground(campaign.getId(), "Own");

        ResponseEntity<?> add = service.addFeature(campaign.getId(), dm.getId(), own.getId(), null);
        ResponseEntity<?> edit = service.editFeature(campaign.getId(), dm.getId(), own.getId(), 1L, null);

        for (ResponseEntity<?> response : List.of(add, edit)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(message(response)).isEqualTo("body is required");
        }
    }

    @Test
    void aBackgroundHasNoSubclassSelection() {
        Background own = persistBackground(campaign.getId(), "Own");

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), own.getId(),
                part(FeatureKind.SUBCLASS_SELECTION, "Path"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("a background can't have a Subclass Selection feature");
    }

    @Test
    void aChoiceTakesFlatOptions() {
        Background own = persistBackground(campaign.getId(), "Own");
        BackgroundDTO withChoice = (BackgroundDTO) service.addFeature(campaign.getId(), dm.getId(), own.getId(),
                part(FeatureKind.CHOICE, "Pick a trinket")).getBody();
        Long choiceId = withChoice.getFeatures().get(0).getId();
        org.wolvitor.dtos.Classes.OptionRequestDTO option = new org.wolvitor.dtos.Classes.OptionRequestDTO();
        option.setName("Lucky coin");
        option.setDescription("d");

        ResponseEntity<?> response = service.addOption(campaign.getId(), dm.getId(), own.getId(), choiceId, option);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(((BackgroundDTO) response.getBody()).getFeatures().get(0).getOptions())
                .extracting(f -> f.getName()).containsExactly("Lucky coin");
    }

    private static FeatureRequestDTO choice(org.wolvitor.enums.SelectionType type) {
        FeatureRequestDTO request = part(FeatureKind.CHOICE, "Pick");
        request.setSelectionType(type);
        if (type == org.wolvitor.enums.SelectionType.PROFICIENCY) {
            request.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.LANGUAGE);
        }
        return request;
    }

    @Test
    void aChoiceIsOptionsOrProficiencyOnly() {
        Background own = persistBackground(campaign.getId(), "Own");
        BackgroundDTO withPart = (BackgroundDTO) service.addFeature(campaign.getId(), dm.getId(), own.getId(),
                part(FeatureKind.GRANTED, "Existing")).getBody();
        Long featureId = withPart.getFeatures().get(0).getId();

        for (org.wolvitor.enums.SelectionType type : List.of(org.wolvitor.enums.SelectionType.ABILITY,
                org.wolvitor.enums.SelectionType.SPELLS, org.wolvitor.enums.SelectionType.FEAT)) {
            FeatureRequestDTO request = choice(type);
            if (type == org.wolvitor.enums.SelectionType.ABILITY) {
                request.setAbilities(List.of(org.wolvitor.enums.Ability.STR));
                request.setAbilityPurpose(org.wolvitor.enums.AbilityPurpose.SCORE_INCREASE);
            }
            if (type == org.wolvitor.enums.SelectionType.SPELLS) {
                request.setSpellLevel(1);
            }
            ResponseEntity<?> add = service.addFeature(campaign.getId(), dm.getId(), own.getId(), request);
            assertThat(add.getStatusCode()).as("add %s", type).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(message(add)).isEqualTo("a background's choice is Options or Proficiency");
        }
        ResponseEntity<?> edit = service.editFeature(campaign.getId(), dm.getId(), own.getId(), featureId,
                choice(org.wolvitor.enums.SelectionType.FEAT));
        assertThat(edit.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(edit)).isEqualTo("a background's choice is Options or Proficiency");

        assertThat(service.addFeature(campaign.getId(), dm.getId(), own.getId(),
                choice(org.wolvitor.enums.SelectionType.PROFICIENCY)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(service.addFeature(campaign.getId(), dm.getId(), own.getId(),
                choice(org.wolvitor.enums.SelectionType.OPTIONS)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void aChoiceHasExactlyOnePickCountsRow() {
        Background own = persistBackground(campaign.getId(), "Own");
        FeatureRequestDTO request = choice(org.wolvitor.enums.SelectionType.OPTIONS);
        request.setPickCounts(List.of(new PickCountRowDTO(1, 1), new PickCountRowDTO(2, 2)));

        ResponseEntity<?> add = service.addFeature(campaign.getId(), dm.getId(), own.getId(), request);

        assertThat(add.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(add)).isEqualTo("a background's choice has exactly one pickCounts row, at level 1");

        BackgroundDTO withPart = (BackgroundDTO) service.addFeature(campaign.getId(), dm.getId(), own.getId(),
                choice(org.wolvitor.enums.SelectionType.OPTIONS)).getBody();
        ResponseEntity<?> edit = service.editFeature(campaign.getId(), dm.getId(), own.getId(),
                withPart.getFeatures().get(0).getId(), request);
        assertThat(edit.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(edit)).isEqualTo("a background's choice has exactly one pickCounts row, at level 1");
    }

    // --- characters on a background (Part C2) ---

    private Character persistCharacter(Background background) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName("PC");
        character.setLinkedBackground(background);
        entityManager.persist(character);
        return character;
    }

    @Test
    void deleteGuard() {
        Background own = persistBackground(campaign.getId(), "Own");
        Character first = persistCharacter(own);
        Character second = persistCharacter(own);
        entityManager.flush();

        ResponseEntity<?> two = service.deleteBackground(campaign.getId(), dm.getId(), own.getId());
        assertThat(two.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(two)).isEqualTo("This background has 2 characters; remove it from them first.");

        second.setLinkedBackground(null);
        entityManager.flush();
        ResponseEntity<?> one = service.deleteBackground(campaign.getId(), dm.getId(), own.getId());
        assertThat(one.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(one)).isEqualTo("This background has 1 character; remove it from them first.");
        assertThat(backgroundRepository.findById(own.getId())).isPresent();

        first.setLinkedBackground(null);
        entityManager.flush();
        assertThat(service.deleteBackground(campaign.getId(), dm.getId(), own.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    private Long addChoice(Background background, FeatureRequestDTO request) {
        BackgroundDTO dto = (BackgroundDTO) service.addFeature(campaign.getId(), dm.getId(), background.getId(), request)
                .getBody();
        return dto.getFeatures().get(dto.getFeatures().size() - 1).getId();
    }

    private static FeatureRequestDTO languages(int picks, String... allowed) {
        FeatureRequestDTO request = choice(org.wolvitor.enums.SelectionType.PROFICIENCY);
        request.setAllowedValues(List.of(allowed));
        request.setPickCounts(List.of(new PickCountRowDTO(1, picks)));
        return request;
    }

    private long pickCount() {
        return entityManager.getEntityManager().createQuery("SELECT count(p) FROM CharacterPick p", Long.class)
                .getSingleResult();
    }

    @Test
    void pickedPartsAreGuarded() {
        Background own = persistBackground(campaign.getId(), "Own");
        Long languageId = addChoice(own, languages(2, "ELVISH", "DWARVISH", "GIANT"));
        Feature languageChoice = entityManager.find(Feature.class, languageId);
        Character character = persistCharacter(own);
        character.getPicks().add(CharacterPick.value(character, languageChoice, "ELVISH"));
        character.getPicks().add(CharacterPick.value(character, languageChoice, "DWARVISH"));
        entityManager.flush();

        // Removing the picked choice.
        ResponseEntity<?> removed = service.removeFeature(campaign.getId(), dm.getId(), own.getId(), languageId);
        assertThat(removed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(removed)).isEqualTo("a character has picked 'Pick' or something inside it; it can't be deleted");

        // Taking a picked value off the allowed list.
        ResponseEntity<?> narrowed = service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId,
                languages(2, "DWARVISH", "GIANT"));
        assertThat(narrowed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(narrowed)).isEqualTo("a character picked 'ELVISH' for 'Pick'; keep it in the allowed list");

        // Fewer picks than a character made.
        ResponseEntity<?> fewer = service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId,
                languages(1, "ELVISH", "DWARVISH"));
        assertThat(fewer.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(fewer)).isEqualTo("a character made 2 picks for 'Pick'; it can't allow fewer");

        // Another category.
        FeatureRequestDTO tools = languages(2);
        tools.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.TOOL);
        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId, tools).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        // An edit that keeps every pick is fine; an open list keeps them too.
        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId,
                languages(2, "ELVISH", "DWARVISH")).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId,
                languages(2)).getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        assertThat(pickCount()).isEqualTo(2);
    }

    @Test
    void pickedOptionsAndSkillsAreGuarded() {
        Background own = persistBackground(campaign.getId(), "Own");
        Long choiceId = addChoice(own, choice(org.wolvitor.enums.SelectionType.OPTIONS));
        org.wolvitor.dtos.Classes.OptionRequestDTO option = new org.wolvitor.dtos.Classes.OptionRequestDTO();
        option.setName("Kept");
        option.setDescription("d");
        service.addOption(campaign.getId(), dm.getId(), own.getId(), choiceId, option);
        option.setName("Free");
        service.addOption(campaign.getId(), dm.getId(), own.getId(), choiceId, option);
        entityManager.flush();
        Feature optionChoice = entityManager.find(Feature.class, choiceId);
        Feature kept = optionChoice.getOptions().get(0);
        Feature free = optionChoice.getOptions().get(1);

        SkillDefinition insight = entityManager.persist(new SkillDefinition());
        SkillDefinition religion = entityManager.persist(new SkillDefinition());
        FeatureRequestDTO skills = choice(org.wolvitor.enums.SelectionType.PROFICIENCY);
        skills.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.SKILL);
        skills.setAllowedSkillIds(List.of(insight.getId(), religion.getId()));
        Long skillChoiceId = addChoice(own, skills);
        Character character = persistCharacter(own);
        character.getPicks().add(CharacterPick.option(character, optionChoice, kept));
        character.getPicks().add(CharacterPick.skill(character,
                entityManager.find(Feature.class, skillChoiceId), insight));
        entityManager.flush();

        assertThat(service.removeFeature(campaign.getId(), dm.getId(), own.getId(), kept.getId()).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        // The choice holding a picked option is guarded too; an unpicked option is free.
        assertThat(service.removeFeature(campaign.getId(), dm.getId(), own.getId(), choiceId).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(service.removeFeature(campaign.getId(), dm.getId(), own.getId(), free.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        FeatureRequestDTO narrowed = choice(org.wolvitor.enums.SelectionType.PROFICIENCY);
        narrowed.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.SKILL);
        narrowed.setAllowedSkillIds(List.of(religion.getId()));
        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), skillChoiceId, narrowed)
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        entityManager.flush();
        assertThat(pickCount()).isEqualTo(2);
    }

    @Test
    void deleteRemovesTheTree() {
        CatalogItem rope = persistItem(null, "Rope");
        BackgroundDTO created = (BackgroundDTO) service.createBackground(campaign.getId(), dm.getId(),
                request("Doomed", 3, List.of(row(1, null, rope.getId())))).getBody();
        Background background = backgroundRepository.findById(created.getId()).orElseThrow();
        service.addFeature(campaign.getId(), dm.getId(), background.getId(), part(FeatureKind.GRANTED, "Part"));
        entityManager.flush();
        entityManager.clear();
        assertThat(featureRepository.count()).isPositive();
        long featuresBefore = featureRepository.count();

        ResponseEntity<?> response = service.deleteBackground(campaign.getId(), dm.getId(), created.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(backgroundRepository.findById(created.getId())).isEmpty();
        assertThat(featureRepository.count()).isEqualTo(featuresBefore - 1);
        // The catalogue item the equipment named stays.
        assertThat(entityManager.find(CatalogItem.class, rope.getId())).isNotNull();
        assertThat(service.getBackground(campaign.getId(), dm.getId(), created.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

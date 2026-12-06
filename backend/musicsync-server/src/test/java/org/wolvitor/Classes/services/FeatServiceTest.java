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
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.dtos.Feats.FeatDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteRequestDTO;
import org.wolvitor.dtos.Feats.FeatRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// FeatService: the DM feat routes (feats D1-D3, D9, D20, D22; A7) on
// FeatCatalog's visibility and name rules. Task 3 adds the tree tests,
// Task 4 the part-level 409s.
@DataJpaTest
@Import({FeatService.class, FeatCatalog.class, FeatureTreeOperations.class, ActionPassiveRules.class,
        SubclassCatalog.class, FeatPickRules.class, org.wolvitor.Spells.services.ClassSpellLists.class})
class FeatServiceTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private FeatService service;
    @Autowired private FeatCatalog catalog;

    private User dm;
    private Campaign campaign;
    private Campaign otherCampaign;

    @BeforeEach
    void seedCampaigns() {
        dm = entityManager.persist(new User(null, "DM", "dm@feat-service.invalid",
                null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Feat Service Campaign", "code-fs-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Feat Service Campaign", false)));
        User otherDm = entityManager.persist(new User(null, "Other DM", "other-dm@feat-service.invalid",
                null, null, true, null, null));
        otherCampaign = entityManager.persist(new Campaign("Other Feat Campaign", "code-fs-2",
                new ArrayList<>(List.of(otherDm)), otherDm, Collections.emptyList(),
                new SettingsEntity(null, "Other Feat Campaign", false)));
    }

    private Feat persistFeat(Long campaignId, String name) {
        Feat feat = new Feat(null, campaignId, name);
        entityManager.persist(feat);
        entityManager.flush();
        return feat;
    }

    private Character persistCharacter(Long campaignId) {
        Character character = new Character();
        character.setCampaignId(campaignId);
        entityManager.persist(character);
        return character;
    }

    private CharacterFeat link(Character character, Feat feat, int position) {
        CharacterFeat row = new CharacterFeat(null, character, feat.getName(), feat, position);
        entityManager.persist(row);
        entityManager.flush();
        return row;
    }

    private static FeatRequestDTO request(String name, List<FeatPrerequisiteRequestDTO> prerequisites) {
        FeatRequestDTO request = new FeatRequestDTO();
        request.setName(name);
        request.setRepeatable(false);
        request.setPrerequisites(prerequisites);
        return request;
    }

    private static FeatPrerequisiteRequestDTO prerequisite(FeatPrerequisiteType type) {
        FeatPrerequisiteRequestDTO prerequisite = new FeatPrerequisiteRequestDTO();
        prerequisite.setType(type);
        return prerequisite;
    }

    private static String message(ResponseEntity<?> response) {
        return ((Map<?, ?>) response.getBody()).get("message").toString();
    }

    @Test
    void createsAHomebrewFeatWithItsPrerequisitesInOrder() { // D3, D9
        Feat alert = persistFeat(null, "Alert");
        FeatPrerequisiteRequestDTO ability = prerequisite(FeatPrerequisiteType.MIN_ABILITY);
        ability.setValue(13);
        ability.setAbilities(List.of(Ability.DEX, Ability.STR));
        FeatPrerequisiteRequestDTO requires = prerequisite(FeatPrerequisiteType.FEAT);
        requires.setRequiredFeatId(alert.getId());
        FeatPrerequisiteRequestDTO armor = prerequisite(FeatPrerequisiteType.PROFICIENCY);
        armor.setProficiencyCategory(ProficiencyCategory.ARMOR);
        armor.setProficiencyValue("MEDIUM_ARMOR");
        FeatPrerequisiteRequestDTO text = prerequisite(FeatPrerequisiteType.TEXT);
        text.setText("  Worships a storm god ");
        FeatRequestDTO request = request("Storm Dancer (Nox)", List.of(ability, requires, armor, text));
        request.setRepeatable(true);
        request.setDescription("Dance in the rain.");

        ResponseEntity<?> response = service.createFeat(campaign.getId(), dm.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        FeatDTO dto = (FeatDTO) response.getBody();
        assertThat(dto.isGlobal()).isFalse();
        assertThat(dto.getCampaignId()).isEqualTo(campaign.getId());
        assertThat(dto.isRepeatable()).isTrue();
        assertThat(dto.getPrerequisites()).extracting(FeatPrerequisiteDTO::getType).containsExactly(
                FeatPrerequisiteType.MIN_ABILITY, FeatPrerequisiteType.FEAT, FeatPrerequisiteType.PROFICIENCY,
                FeatPrerequisiteType.TEXT);
        assertThat(dto.getPrerequisites().get(0).getAbilities()).containsExactly(Ability.STR, Ability.DEX);
        assertThat(dto.getPrerequisites().get(1).getRequiredFeatName()).isEqualTo("Alert");
        assertThat(dto.getPrerequisites().get(2).getProficiencyValue()).isEqualTo("MEDIUM_ARMOR");
        assertThat(dto.getPrerequisites().get(3).getText()).isEqualTo("Worships a storm god");
    }

    @Test
    void namesAreUniqueAcrossGlobalsAndTheCampaign() { // D2 [mutate]
        persistFeat(null, "Alert");
        persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        persistFeat(otherCampaign.getId(), "Sky Dancer (Other)");

        ResponseEntity<?> global = service.createFeat(campaign.getId(), dm.getId(), request("  alert ", List.of()));
        ResponseEntity<?> sameCampaign = service.createFeat(campaign.getId(), dm.getId(),
                request("STORM DANCER (NOX)", List.of()));
        ResponseEntity<?> otherCampaignName = service.createFeat(campaign.getId(), dm.getId(),
                request("Sky Dancer (Other)", List.of()));
        ResponseEntity<?> notNormalised = service.createFeat(campaign.getId(), dm.getId(),
                request("Alert (Nox)", List.of()));

        assertThat(global.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(global)).isEqualTo("Alert is an SRD feat; use a different name, e.g. 'Alert (Homebrew)'");
        assertThat(sameCampaign.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(sameCampaign)).isEqualTo("a feat named 'STORM DANCER (NOX)' already exists in this campaign");
        assertThat(otherCampaignName.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(notNormalised.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void aRenameMayKeepItsOwnName() {
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        persistFeat(campaign.getId(), "Sky Dancer (Nox)");

        assertThat(service.updateFeat(campaign.getId(), dm.getId(), feat.getId(),
                request("storm dancer (nox)", List.of())).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(service.updateFeat(campaign.getId(), dm.getId(), feat.getId(),
                request("Sky Dancer (Nox)", List.of())).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void anUpdateNeedsThePrerequisitesAndRepeatable() { // D22, A7 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        FeatRequestDTO noList = request("Storm Dancer (Nox)", null);
        FeatRequestDTO noFlag = request("Storm Dancer (Nox)", List.of());
        noFlag.setRepeatable(null);

        ResponseEntity<?> first = service.updateFeat(campaign.getId(), dm.getId(), feat.getId(), noList);
        ResponseEntity<?> second = service.updateFeat(campaign.getId(), dm.getId(), feat.getId(), noFlag);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(first)).isEqualTo("prerequisites and repeatable are required; send [] for no prerequisites");
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void anUpdateReplacesThePrerequisiteList() {
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        FeatPrerequisiteRequestDTO level = prerequisite(FeatPrerequisiteType.MIN_LEVEL);
        level.setValue(4);
        service.updateFeat(campaign.getId(), dm.getId(), feat.getId(),
                request("Storm Dancer (Nox)", List.of(level, prerequisite(FeatPrerequisiteType.SPELLCASTING))));
        entityManager.flush();

        FeatDTO dto = (FeatDTO) service.updateFeat(campaign.getId(), dm.getId(), feat.getId(),
                request("Storm Dancer (Nox)", List.of(prerequisite(FeatPrerequisiteType.SPELLCASTING)))).getBody();
        entityManager.flush();

        assertThat(dto.getPrerequisites()).extracting(FeatPrerequisiteDTO::getType)
                .containsExactly(FeatPrerequisiteType.SPELLCASTING);
        assertThat(entityManager.getEntityManager()
                .createQuery("select count(p) from FeatPrerequisite p", Long.class).getSingleResult()).isEqualTo(1L);
    }

    @Test
    void eachPrerequisiteTypeIsChecked() { // D9 [mutate]
        FeatPrerequisiteRequestDTO noType = prerequisite(null);
        FeatPrerequisiteRequestDTO levelZero = prerequisite(FeatPrerequisiteType.MIN_LEVEL);
        levelZero.setValue(0);
        FeatPrerequisiteRequestDTO noAbilities = prerequisite(FeatPrerequisiteType.MIN_ABILITY);
        noAbilities.setValue(13);
        FeatPrerequisiteRequestDTO wrongArmor = prerequisite(FeatPrerequisiteType.PROFICIENCY);
        wrongArmor.setProficiencyCategory(ProficiencyCategory.ARMOR);
        wrongArmor.setProficiencyValue("LONGSWORD");
        FeatPrerequisiteRequestDTO blankText = prerequisite(FeatPrerequisiteType.TEXT);
        blankText.setText("  ");

        assertThat(message(service.createFeat(campaign.getId(), dm.getId(), request("A (Nox)", List.of(noType)))))
                .isEqualTo("every prerequisite needs a type");
        assertThat(message(service.createFeat(campaign.getId(), dm.getId(), request("A (Nox)", List.of(levelZero)))))
                .isEqualTo("a MIN_LEVEL prerequisite needs a value between 1 and 20");
        assertThat(message(service.createFeat(campaign.getId(), dm.getId(), request("A (Nox)", List.of(noAbilities)))))
                .isEqualTo("a MIN_ABILITY prerequisite needs a value between 1 and 30 and at least one ability");
        assertThat(message(service.createFeat(campaign.getId(), dm.getId(), request("A (Nox)", List.of(wrongArmor)))))
                .isEqualTo("'LONGSWORD' is not a ARMOR proficiency");
        assertThat(message(service.createFeat(campaign.getId(), dm.getId(), request("A (Nox)", List.of(blankText)))))
                .isEqualTo("a TEXT prerequisite needs text");
    }

    @Test
    void aLanguagePrerequisiteIsStillRejected() { // languages are grantable, never a prerequisite
        FeatPrerequisiteRequestDTO language = prerequisite(FeatPrerequisiteType.PROFICIENCY);
        language.setProficiencyCategory(ProficiencyCategory.LANGUAGE);
        language.setProficiencyValue("ELVISH");

        ResponseEntity<?> response = service.createFeat(campaign.getId(), dm.getId(),
                request("A (Nox)", List.of(language)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("LANGUAGE is not allowed as a feat prerequisite");
    }

    @Test
    void aFeatPrerequisiteMustHaveARequiredFeatId() { // D9: FEAT with no requiredFeatId
        FeatPrerequisiteRequestDTO noRequiredFeat = prerequisite(FeatPrerequisiteType.FEAT);

        ResponseEntity<?> response = service.createFeat(campaign.getId(), dm.getId(),
                request("A (Nox)", List.of(noRequiredFeat)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("a FEAT prerequisite needs a requiredFeatId");
    }

    @Test
    void aProficiencyPrerequisiteNeedsItsCategoryAndValue() { // D9: PROFICIENCY missing fields
        FeatPrerequisiteRequestDTO noCategory = prerequisite(FeatPrerequisiteType.PROFICIENCY);
        noCategory.setProficiencyValue("MEDIUM_ARMOR");
        FeatPrerequisiteRequestDTO noValue = prerequisite(FeatPrerequisiteType.PROFICIENCY);
        noValue.setProficiencyCategory(ProficiencyCategory.ARMOR);

        ResponseEntity<?> missingCategory = service.createFeat(campaign.getId(), dm.getId(),
                request("A (Nox)", List.of(noCategory)));
        ResponseEntity<?> missingValue = service.createFeat(campaign.getId(), dm.getId(),
                request("B (Nox)", List.of(noValue)));

        assertThat(missingCategory.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(missingCategory))
                .isEqualTo("a PROFICIENCY prerequisite needs a proficiencyCategory and a proficiencyValue");
        assertThat(missingValue.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(missingValue))
                .isEqualTo("a PROFICIENCY prerequisite needs a proficiencyCategory and a proficiencyValue");
    }

    @Test
    void aTextPrerequisiteCantExceed500Characters() { // D9: TEXT over 500 chars
        FeatPrerequisiteRequestDTO tooLong = prerequisite(FeatPrerequisiteType.TEXT);
        tooLong.setText("x".repeat(501));

        ResponseEntity<?> response = service.createFeat(campaign.getId(), dm.getId(),
                request("A (Nox)", List.of(tooLong)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("prerequisite text must be at most 500 characters");
    }

    @Test
    void aFeatNeedsAName() { // name validation: blank
        ResponseEntity<?> blank = service.createFeat(campaign.getId(), dm.getId(), request("   ", List.of()));
        ResponseEntity<?> missing = service.createFeat(campaign.getId(), dm.getId(), request(null, List.of()));

        assertThat(blank.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(blank)).isEqualTo("name is required");
        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(missing)).isEqualTo("name is required");
    }

    @Test
    void aFeatNameCantExceed120Characters() { // name validation: too long
        ResponseEntity<?> response = service.createFeat(campaign.getId(), dm.getId(),
                request("x".repeat(121), List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("name must be at most 120 characters");
    }

    @Test
    void aFeatPrerequisiteMustBeVisibleAndNotTheFeatItself() { // D9 [mutate]
        Feat own = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        Feat foreign = persistFeat(otherCampaign.getId(), "Sky Dancer (Other)");
        FeatPrerequisiteRequestDTO requiresForeign = prerequisite(FeatPrerequisiteType.FEAT);
        requiresForeign.setRequiredFeatId(foreign.getId());
        FeatPrerequisiteRequestDTO requiresSelf = prerequisite(FeatPrerequisiteType.FEAT);
        requiresSelf.setRequiredFeatId(own.getId());

        ResponseEntity<?> foreignResponse = service.createFeat(campaign.getId(), dm.getId(),
                request("B (Nox)", List.of(requiresForeign)));
        ResponseEntity<?> selfResponse = service.updateFeat(campaign.getId(), dm.getId(), own.getId(),
                request("Storm Dancer (Nox)", List.of(requiresSelf)));

        assertThat(message(foreignResponse)).isEqualTo("requiredFeatId must be a global feat or a feat of this campaign");
        assertThat(message(selfResponse)).isEqualTo("a feat can't require itself");
    }

    @Test
    void aGlobalOwnerSeesOnlyGlobalFeats() { // D9: a global feat may point only at globals [mutate]
        Feat global = persistFeat(null, "Alert");
        Feat homebrew = persistFeat(campaign.getId(), "Storm Dancer (Nox)");

        assertThat(catalog.findVisible(null, global.getId())).contains(global);
        assertThat(catalog.findVisible(null, homebrew.getId())).isEmpty();
        assertThat(catalog.findVisible(campaign.getId(), homebrew.getId())).contains(homebrew);
        assertThat(catalog.findVisible(otherCampaign.getId(), homebrew.getId())).isEmpty();
    }

    @Test
    void globalAndForeignFeatsAreNotWritable() { // D2
        Feat global = persistFeat(null, "Alert");
        Feat foreign = persistFeat(otherCampaign.getId(), "Sky Dancer (Other)");

        assertThat(service.updateFeat(campaign.getId(), dm.getId(), global.getId(), request("Alert 2", List.of()))
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteFeat(campaign.getId(), dm.getId(), global.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteFeat(campaign.getId(), dm.getId(), foreign.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.getFeat(campaign.getId(), dm.getId(), global.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(service.getFeat(campaign.getId(), dm.getId(), foreign.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void aLinkedFeatCantBeDeleted() { // D20 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        link(persistCharacter(campaign.getId()), feat, 0);

        ResponseEntity<?> response = service.deleteFeat(campaign.getId(), dm.getId(), feat.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(response)).isEqualTo("Storm Dancer (Nox) is linked to 1 character feat row; unlink it first");
    }

    @Test
    void aRequiredFeatCantBeDeleted() { // D20 [mutate]
        Feat required = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        Feat dependent = persistFeat(campaign.getId(), "Thunder Dancer (Nox)");
        FeatPrerequisite prerequisite = new FeatPrerequisite(null, dependent, 0, FeatPrerequisiteType.FEAT);
        prerequisite.setRequiredFeat(required);
        dependent.getPrerequisites().add(prerequisite);
        entityManager.persist(prerequisite);
        entityManager.flush();

        ResponseEntity<?> response = service.deleteFeat(campaign.getId(), dm.getId(), required.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(response)).isEqualTo(
                "Storm Dancer (Nox) is a prerequisite of 'Thunder Dancer (Nox)'; remove that prerequisite first");
    }

    @Test
    void anUnusedFeatIsDeleted() {
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");

        assertThat(service.deleteFeat(campaign.getId(), dm.getId(), feat.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        assertThat(entityManager.find(Feat.class, feat.getId())).isNull();
    }

    @Test
    void repeatableStaysOnWhileACharacterHasTheFeatTwice() { // D20 [mutate]
        Feat twice = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        twice.setRepeatable(true);
        Feat once = persistFeat(campaign.getId(), "Sky Dancer (Nox)");
        once.setRepeatable(true);
        Character character = persistCharacter(campaign.getId());
        link(character, twice, 0);
        link(character, twice, 1);
        link(character, once, 2);

        ResponseEntity<?> blocked = service.updateFeat(campaign.getId(), dm.getId(), twice.getId(),
                request("Storm Dancer (Nox)", List.of()));
        ResponseEntity<?> allowed = service.updateFeat(campaign.getId(), dm.getId(), once.getId(),
                request("Sky Dancer (Nox)", List.of()));

        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(blocked)).isEqualTo(
                "1 character has Storm Dancer (Nox) more than once; it must stay repeatable");
        assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((FeatDTO) allowed.getBody()).isRepeatable()).isFalse();
    }

    @Test
    void theListShowsGlobalsThenTheCampaignsFeats() {
        persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        persistFeat(null, "Alert");
        persistFeat(otherCampaign.getId(), "Sky Dancer (Other)");
        entityManager.clear();

        @SuppressWarnings("unchecked")
        List<FeatDTO> feats = (List<FeatDTO>) service.listFeats(campaign.getId(), dm.getId()).getBody();

        assertThat(feats).extracting(FeatDTO::getName).containsExactly("Alert", "Storm Dancer (Nox)");
        assertThat(feats).extracting(FeatDTO::isGlobal).containsExactly(true, false);
    }

    @Test
    void onlyTheDmMayUseTheRoutes() {
        assertThat(service.listFeats(campaign.getId(), 999_999L).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.createFeat(campaign.getId(), 999_999L, request("X", List.of())).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    // --- Task 3: the feat's feature tree (D4-D8) ---

    private static FeatureRequestDTO part(FeatureKind kind, String name) {
        FeatureRequestDTO request = new FeatureRequestDTO(null, "d", null, null);
        request.setKind(kind);
        request.setName(name);
        if (kind == FeatureKind.CHOICE) {
            request.setPickCounts(List.of(new PickCountRowDTO(1, 1)));
        }
        return request;
    }

    private static FeatureRequestDTO abilitySelection(String name, int picks, Ability... abilities) {
        FeatureRequestDTO request = part(FeatureKind.CHOICE, name);
        request.setPickCounts(List.of(new PickCountRowDTO(1, picks)));
        request.setSelectionType(SelectionType.ABILITY);
        request.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        request.setAbilities(List.of(abilities));
        return request;
    }

    private static FeatureRequestDTO spellSelection(String name, Integer level, Long classId) {
        FeatureRequestDTO request = part(FeatureKind.CHOICE, name);
        request.setSelectionType(SelectionType.SPELLS);
        request.setSpellLevel(level);
        request.setSpellClassId(classId);
        return request;
    }

    private static FeatureDTO named(List<FeatureDTO> features, String name) {
        return features.stream().filter(f -> f.getName().equals(name)).findFirst().orElseThrow();
    }

    private CharacterClass persistClass(Long campaignId, String name) {
        CharacterClass cls = new CharacterClass(null, campaignId, name, new ArrayList<>());
        entityManager.persist(cls);
        entityManager.flush();
        return cls;
    }

    @Test
    void featPartsAreStoredAtLevel1() { // D5, A8 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        FeatureRequestDTO request = part(FeatureKind.GRANTED, "Rain Step");
        request.setLevel(7);

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), feat.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(named(((FeatDTO) response.getBody()).getFeatures(), "Rain Step").getLevel()).isEqualTo(1);
    }

    @Test
    void aTreeWriteWithoutABodyIsRejected() { // "body is required"
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");

        ResponseEntity<?> add = service.addFeature(campaign.getId(), dm.getId(), feat.getId(), null);
        ResponseEntity<?> edit = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), 1L, null);
        ResponseEntity<?> nested = service.addSelection(campaign.getId(), dm.getId(), feat.getId(), 1L, null);

        for (ResponseEntity<?> response : List.of(add, edit, nested)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(message(response)).isEqualTo("body is required");
        }
    }

    @Test
    void aFeatHasNoSubclassSelection() { // D4 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                part(FeatureKind.SUBCLASS_SELECTION, "Path"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("a feat can't have a Subclass Selection feature");
    }

    @Test
    void anAbilitySelectionNeedsAbilitiesAPurposeAndEnoughChoices() { // D7, D8 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Resilient (Nox)");
        FeatureRequestDTO noPurpose = abilitySelection("A", 1, Ability.CON);
        noPurpose.setAbilityPurpose(null);
        FeatureRequestDTO repeat = abilitySelection("Improvement", 2, Ability.CON);
        repeat.setAllowRepeat(true);

        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(), abilitySelection("A", 1))))
                .isEqualTo("an Ability Selection needs at least one ability");
        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(), noPurpose)))
                .isEqualTo("an Ability Selection needs a purpose: SPELLCASTING or SCORE_INCREASE");
        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                abilitySelection("A", 2, Ability.CON))))
                .isEqualTo("picks can't exceed the number of allowed abilities unless allowRepeat is on");
        ResponseEntity<?> ok = service.addFeature(campaign.getId(), dm.getId(), feat.getId(), repeat);
        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        FeatureDTO dto = named(((FeatDTO) ok.getBody()).getFeatures(), "Improvement");
        assertThat(dto.getSelectionType()).isEqualTo(SelectionType.ABILITY);
        assertThat(dto.isAllowRepeat()).isTrue();
        assertThat(dto.getAbilities()).containsExactly(Ability.CON);
    }

    @Test
    void withAllowRepeatPicksCantExceedTwiceTheAllowedAbilities() { // Ruling F1 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Improvement (Nox)");
        FeatureRequestDTO exactlyTwice = abilitySelection("Improvement", 4, Ability.CON, Ability.WIS);
        exactlyTwice.setAllowRepeat(true);
        FeatureRequestDTO oneOver = abilitySelection("Improvement", 5, Ability.CON, Ability.WIS);
        oneOver.setAllowRepeat(true);

        ResponseEntity<?> ok = service.addFeature(campaign.getId(), dm.getId(), feat.getId(), exactlyTwice);
        ResponseEntity<?> rejected = service.addFeature(campaign.getId(), dm.getId(), feat.getId(), oneOver);

        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(rejected))
                .isEqualTo("picks can't exceed twice the number of allowed abilities, even with allowRepeat on");
    }

    @Test
    void aSpellsSelectionNeedsALevelAndAVisibleClass() { // D7, D9 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Magic Initiate (Nox)");
        CharacterClass wizard = persistClass(null, "Wizard");
        CharacterClass own = persistClass(campaign.getId(), "Runecaster (Nox)");
        CharacterClass foreign = persistClass(otherCampaign.getId(), "Runecaster (Other)");

        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                spellSelection("A", null, null)))).isEqualTo("a Spells Selection needs a spellLevel between 0 and 9");
        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                spellSelection("A", 10, null)))).isEqualTo("a Spells Selection needs a spellLevel between 0 and 9");
        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                spellSelection("A", 0, foreign.getId()))))
                .isEqualTo("spellClassId must be a global class or a class of this campaign");
        assertThat(service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                spellSelection("Own", 1, own.getId())).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        FeatDTO dto = (FeatDTO) service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                spellSelection("Cantrips", 0, wizard.getId())).getBody();
        assertThat(named(dto.getFeatures(), "Cantrips").getSpellClassId()).isEqualTo(wizard.getId());
        assertThat(named(dto.getFeatures(), "Cantrips").getSpellLevel()).isZero();
    }

    @Test
    void fieldsOfAnotherSelectionTypeAreRejected() { // D7
        Feat feat = persistFeat(campaign.getId(), "Magic Initiate (Nox)");
        FeatureRequestDTO spellsWithAbilities = spellSelection("A", 0, null);
        spellsWithAbilities.setAbilities(List.of(Ability.INT));
        FeatureRequestDTO optionsWithLevel = part(FeatureKind.CHOICE, "B");
        optionsWithLevel.setSpellLevel(1);

        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(), spellsWithAbilities)))
                .isEqualTo("abilities, abilityPurpose and allowRepeat belong to an Ability Selection");
        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(), optionsWithLevel)))
                .isEqualTo("spellLevel and spellClassId belong to a Spells Selection");
    }

    @Test
    void aFeatSelectionHasExactlyOnePickCountRow() { // D8
        Feat feat = persistFeat(campaign.getId(), "Storm Dancer (Nox)");
        FeatureRequestDTO twoRows = part(FeatureKind.CHOICE, "Style");
        twoRows.setPickCounts(List.of(new PickCountRowDTO(1, 1), new PickCountRowDTO(5, 2)));

        assertThat(message(service.addFeature(campaign.getId(), dm.getId(), feat.getId(), twoRows)))
                .isEqualTo("a feat's Selection has exactly one pickCounts row, at level 1");
    }

    @Test
    void theSelectionTypeIsFixed() { // D7 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Resilient (Nox)");
        FeatDTO created = (FeatDTO) service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                abilitySelection("Ability", 1, Ability.CON, Ability.WIS)).getBody();
        Long selectionId = named(created.getFeatures(), "Ability").getId();

        ResponseEntity<?> response = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), selectionId,
                spellSelection("Ability", 0, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("selectionType can't change; delete the Selection and create a new one");
    }

    @Test
    void nestingStopsAtSelectionOptionSelection() { // D6 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Magic Initiate (Nox)");
        FeatDTO afterChoice = (FeatDTO) service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                part(FeatureKind.CHOICE, "Spell List")).getBody();
        Long spellListId = named(afterChoice.getFeatures(), "Spell List").getId();
        FeatDTO afterOption = (FeatDTO) service.addOption(campaign.getId(), dm.getId(), feat.getId(), spellListId,
                new OptionRequestDTO("Wizard", "Arcane.", null, null)).getBody();
        Long wizardId = named(afterOption.getFeatures(), "Spell List").getOptions().get(0).getId();
        FeatDTO afterGranted = (FeatDTO) service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                part(FeatureKind.GRANTED, "Spark")).getBody();
        Long grantedId = named(afterGranted.getFeatures(), "Spark").getId();

        ResponseEntity<?> nested = service.addSelection(campaign.getId(), dm.getId(), feat.getId(), wizardId,
                part(FeatureKind.CHOICE, "Focus"));
        assertThat(nested.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        FeatureDTO focus = named(((FeatDTO) nested.getBody()).getFeatures(), "Spell List")
                .getOptions().get(0).getOptions().get(0);
        assertThat(focus.getName()).isEqualTo("Focus");
        assertThat(focus.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(focus.getSelectionType()).isEqualTo(SelectionType.OPTIONS);

        FeatDTO afterStaff = (FeatDTO) service.addOption(campaign.getId(), dm.getId(), feat.getId(), focus.getId(),
                new OptionRequestDTO("Staff", "A staff.", null, null)).getBody();
        Long staffId = named(afterStaff.getFeatures(), "Spell List").getOptions().get(0)
                .getOptions().get(0).getOptions().get(0).getId();

        assertThat(message(service.addSelection(campaign.getId(), dm.getId(), feat.getId(), staffId,
                part(FeatureKind.CHOICE, "Too Deep")))).isEqualTo("a nested Selection's options can't hold Selections");
        assertThat(message(service.addSelection(campaign.getId(), dm.getId(), feat.getId(), grantedId,
                part(FeatureKind.CHOICE, "Under Granted")))).isEqualTo("a Selection can only be nested under an option");
        assertThat(message(service.addSelection(campaign.getId(), dm.getId(), feat.getId(), wizardId,
                part(FeatureKind.GRANTED, "Not A Selection")))).isEqualTo("only a Selection can be nested under an option");
    }

    @Test
    void onlyAnOptionsSelectionHasOptions() { // D7
        Feat feat = persistFeat(campaign.getId(), "Resilient (Nox)");
        FeatDTO created = (FeatDTO) service.addFeature(campaign.getId(), dm.getId(), feat.getId(),
                abilitySelection("Ability", 1, Ability.CON)).getBody();

        ResponseEntity<?> response = service.addOption(campaign.getId(), dm.getId(), feat.getId(),
                named(created.getFeatures(), "Ability").getId(), new OptionRequestDTO("Con", "d", null, null));

        assertThat(message(response)).isEqualTo("options can only be added to an Options Selection");
    }

    @Test
    void aGlobalFeatsTreeIsNotWritable() { // D2
        Feat global = persistFeat(null, "Alert");

        assertThat(service.addFeature(campaign.getId(), dm.getId(), global.getId(),
                part(FeatureKind.GRANTED, "Quick")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- Task 4: parts under picks can't be deleted or narrowed (D20) ---

    private Feature persistPart(Feat feat, Feature parent, FeatureKind kind, String name) {
        Feature feature = new Feature(null, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(name);
        feature.setKind(kind);
        if (parent == null) {
            feature.setFeat(feat);
            feat.getFeatures().add(feature);
        } else {
            feature.setParentFeature(parent);
            parent.getOptions().add(feature);
        }
        entityManager.persist(feature);
        return feature;
    }

    private Feature persistSelection(Feat feat, Feature parent, String name, SelectionType type, int picks) {
        Feature selection = persistPart(feat, parent, FeatureKind.CHOICE, name);
        selection.setSelectionType(type);
        FeaturePickCount count = new FeaturePickCount(null, selection, 1, picks);
        selection.getPickCounts().add(count);
        entityManager.persist(count);
        return selection;
    }

    private Spell persistSpell(String name, int level) {
        Spell spell = new Spell();
        spell.setName(name);
        spell.setLevel(level);
        entityManager.persist(spell);
        return spell;
    }

    private static FeatureRequestDTO editOf(Feature selection, SelectionType type, int picks) {
        FeatureRequestDTO request = part(FeatureKind.CHOICE, selection.getName());
        request.setSelectionType(type);
        request.setPickCounts(List.of(new PickCountRowDTO(1, picks)));
        return request;
    }

    @Test
    void aPickedPartOrAnythingHoldingAPickCantBeDeleted() { // D20 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Magic Initiate (Nox)");
        Feature spellList = persistSelection(feat, null, "Spell List", SelectionType.OPTIONS, 1);
        Feature wizard = persistPart(feat, spellList, FeatureKind.OPTION, "Wizard");
        Feature cleric = persistPart(feat, spellList, FeatureKind.OPTION, "Cleric");
        Feature druid = persistPart(feat, spellList, FeatureKind.OPTION, "Druid");
        Feature cantrips = persistSelection(feat, wizard, "Cantrips", SelectionType.SPELLS, 1);
        cantrips.setSpellLevel(0);
        Feature clericCantrips = persistSelection(feat, cleric, "Cleric Cantrips", SelectionType.SPELLS, 1);
        clericCantrips.setSpellLevel(0);
        Feature spark = persistPart(feat, null, FeatureKind.GRANTED, "Spark");
        CharacterFeat row = link(persistCharacter(campaign.getId()), feat, 0);
        entityManager.persist(CharacterFeatPick.option(row, spellList, wizard));
        entityManager.persist(CharacterFeatPick.spell(row, cantrips, persistSpell("Fire Bolt", 0)));
        // A stale pick under an option that isn't picked (D11: it doesn't
        // count on the sheet) still references the nested Selection. Only
        // the subtree walk finds it when Cleric is deleted.
        entityManager.persist(CharacterFeatPick.spell(row, clericCantrips, persistSpell("Sacred Flame", 0)));
        entityManager.flush();

        for (Feature blocked : List.of(cantrips, wizard, spellList, cleric)) {
            ResponseEntity<?> response = service.removeFeature(campaign.getId(), dm.getId(), feat.getId(), blocked.getId());
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(message(response)).isEqualTo("a character has picked '" + blocked.getName()
                    + "' or something inside it; it can't be deleted");
        }
        assertThat(service.removeFeature(campaign.getId(), dm.getId(), feat.getId(), druid.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(service.removeFeature(campaign.getId(), dm.getId(), feat.getId(), spark.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void anAbilitySetCantDropAPickedAbility() { // D20 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Resilient (Nox)");
        Feature ability = persistSelection(feat, null, "Ability", SelectionType.ABILITY, 1);
        ability.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        ability.getSelectionAbilities().addAll(List.of(Ability.CON, Ability.WIS));
        CharacterFeat row = link(persistCharacter(campaign.getId()), feat, 0);
        entityManager.persist(CharacterFeatPick.ability(row, ability, Ability.CON));
        entityManager.flush();
        FeatureRequestDTO narrowed = editOf(ability, SelectionType.ABILITY, 1);
        narrowed.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        narrowed.setAbilities(List.of(Ability.WIS));
        FeatureRequestDTO widened = editOf(ability, SelectionType.ABILITY, 1);
        widened.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        widened.setAbilities(List.of(Ability.CON, Ability.STR));

        ResponseEntity<?> blocked = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), ability.getId(), narrowed);
        ResponseEntity<?> allowed = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), ability.getId(), widened);

        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(blocked)).isEqualTo("a character picked CON for 'Ability'; keep it in the allowed abilities");
        assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void allowRepeatStaysOnWhileAPickRepeats() { // D20 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Improvement (Nox)");
        Feature ability = persistSelection(feat, null, "Ability", SelectionType.ABILITY, 2);
        ability.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        ability.setAllowRepeat(true);
        ability.getSelectionAbilities().addAll(List.of(Ability.STR, Ability.DEX));
        CharacterFeat row = link(persistCharacter(campaign.getId()), feat, 0);
        entityManager.persist(CharacterFeatPick.ability(row, ability, Ability.STR));
        entityManager.persist(CharacterFeatPick.ability(row, ability, Ability.STR));
        entityManager.flush();
        FeatureRequestDTO noRepeat = editOf(ability, SelectionType.ABILITY, 2);
        noRepeat.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        noRepeat.setAbilities(List.of(Ability.STR, Ability.DEX));

        ResponseEntity<?> response = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), ability.getId(), noRepeat);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(response)).isEqualTo("a character picked STR twice for 'Ability'; allowRepeat must stay on");
    }

    @Test
    void aSpellFilterChangeCantExcludeAPickedSpell() { // D20 [mutate]
        Feat feat = persistFeat(campaign.getId(), "Magic Initiate (Nox)");
        CharacterClass wizard = persistClass(null, "Wizard");
        Spell fireBolt = persistSpell("Fire Bolt", 0);
        entityManager.persist(new SpellList(null, campaign.getId(), "Wizard list",
                new ArrayList<>(List.of(wizard)), new ArrayList<>(List.of(fireBolt))));
        Feature cantrips = persistSelection(feat, null, "Cantrips", SelectionType.SPELLS, 1);
        cantrips.setSpellLevel(0);
        CharacterFeat row = link(persistCharacter(campaign.getId()), feat, 0);
        entityManager.persist(CharacterFeatPick.spell(row, cantrips, fireBolt));
        entityManager.flush();
        FeatureRequestDTO levelOne = editOf(cantrips, SelectionType.SPELLS, 1);
        levelOne.setSpellLevel(1);
        FeatureRequestDTO wizardOnly = editOf(cantrips, SelectionType.SPELLS, 1);
        wizardOnly.setSpellLevel(0);
        wizardOnly.setSpellClassId(wizard.getId());

        ResponseEntity<?> blocked = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), cantrips.getId(), levelOne);
        ResponseEntity<?> allowed = service.editFeature(campaign.getId(), dm.getId(), feat.getId(), cantrips.getId(), wizardOnly);

        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(blocked)).isEqualTo(
                "a character picked 'Fire Bolt' for 'Cantrips'; the new spell filter would exclude it");
        assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}

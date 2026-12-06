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
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Species.SpeciesDTO;
import org.wolvitor.dtos.Species.SpeciesRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// SpeciesService: the DM species CRUD routes (species D2-D7, D12; A4-A6),
// built on SpeciesCatalog's visibility, leaf and name rules.
@DataJpaTest
@Import({SpeciesService.class, SpeciesCatalog.class, FeatureTreeOperations.class, ActionPassiveRules.class,
        SubclassCatalog.class, PickedPartGuards.class, FeatPickRules.class,
        org.wolvitor.Spells.services.ClassSpellLists.class})
class SpeciesServiceTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private SpeciesService service;
    @Autowired private SpeciesRepository speciesRepository;

    private User dm;
    private Campaign campaign;
    private Campaign otherCampaign;

    @BeforeEach
    void seedCampaigns() {
        dm = entityManager.persist(new User(null, "DM", "dm@subclass-service.invalid",
                null, null, true, null, null));
        Campaign seeded = entityManager.persist(new Campaign("Subclass Service Campaign", "code-ss-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Subclass Service Campaign", false)));
        campaign = seeded;

        User otherDm = entityManager.persist(new User(null, "Other DM", "other-dm@subclass-service.invalid",
                null, null, true, null, null));
        otherCampaign = entityManager.persist(new Campaign("Other Campaign", "code-ss-2",
                new ArrayList<>(List.of(otherDm)), otherDm, Collections.emptyList(),
                new SettingsEntity(null, "Other Campaign", false)));
    }

    private Species persist(Long campaignId, Species parent, String name) {
        Species species = new Species(null, campaignId, parent, name);
        entityManager.persist(species);
        if (parent != null) {
            parent.getSubspecies().add(species);
        }
        entityManager.flush();
        return species;
    }

    private SpeciesRequestDTO request(String name, Long parentId) {
        SpeciesRequestDTO request = new SpeciesRequestDTO();
        request.setName(name);
        request.setParentId(parentId);
        return request;
    }

    private static String message(ResponseEntity<?> response) {
        return ((Map<?, ?>) response.getBody()).get("message").toString();
    }

    @Test
    void createsATopLevelLeaf() {
        SpeciesRequestDTO request = request("Human (Nox)", null);
        request.setSizes(List.of(SizeEnum.MEDIUM, SizeEnum.SMALL));
        request.setCreatureType(CreatureType.HUMANOID);
        request.setSpellcastingAbilities(List.of(Ability.WIS));

        ResponseEntity<?> response = service.createSpecies(campaign.getId(), dm.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        SpeciesDTO dto = (SpeciesDTO) response.getBody();
        assertThat(dto.isLeaf()).isTrue();
        assertThat(dto.getSizes()).containsExactly(SizeEnum.SMALL, SizeEnum.MEDIUM);
        assertThat(dto.getCampaignId()).isEqualTo(campaign.getId());
    }

    @Test
    void aSubspeciesCopiesItsParentsFieldsUnlessGiven() { // D6, A6 [mutate]
        Species parent = persist(campaign.getId(), null, "Halfling (Nox)");
        parent.getSizes().add(SizeEnum.SMALL);
        parent.setCreatureType(CreatureType.HUMANOID);
        parent.getSpellcastingAbilities().add(Ability.CHA);
        entityManager.flush();

        SpeciesRequestDTO request = request("Lightfoot (Nox)", parent.getId());
        request.setSpellcastingAbilities(List.of());

        SpeciesDTO dto = (SpeciesDTO) service.createSpecies(campaign.getId(), dm.getId(), request).getBody();

        assertThat(dto.getParentId()).isEqualTo(parent.getId());
        assertThat(dto.getSizes()).containsExactly(SizeEnum.SMALL);
        assertThat(dto.getCreatureType()).isEqualTo(CreatureType.HUMANOID);
        assertThat(dto.getSpellcastingAbilities()).isEmpty();
    }

    @Test
    void aSubspeciesCantHaveSubspecies() { // D2 [mutate]
        Species parent = persist(campaign.getId(), null, "Halfling (Nox)");
        Species child = persist(campaign.getId(), parent, "Lightfoot (Nox)");

        ResponseEntity<?> response = service.createSpecies(campaign.getId(), dm.getId(), request("Deep", child.getId()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("a subspecies can't have subspecies");
    }

    @Test
    void aHomebrewSubspeciesMayGoUnderAGlobalParentButNotAGlobalLeaf() { // D4 [mutate]
        Species globalParent = persist(null, null, "Halfling");
        persist(null, globalParent, "Stout Halfling");
        Species globalLeaf = persist(null, null, "Human");

        ResponseEntity<?> ok = service.createSpecies(campaign.getId(), dm.getId(),
                request("Ghostwise Halfling", globalParent.getId()));
        ResponseEntity<?> rejected = service.createSpecies(campaign.getId(), dm.getId(),
                request("Mark of Making Human", globalLeaf.getId()));

        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(rejected)).isEqualTo("Human is an SRD species without subspecies; it can't get homebrew subspecies");
    }

    @Test
    void aParentFromAnotherCampaignIsRejected() {
        Species foreign = persist(otherCampaign.getId(), null, "Foreign");

        ResponseEntity<?> response = service.createSpecies(campaign.getId(), dm.getId(), request("Child", foreign.getId()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aLeafWithFeaturesOrLinkedCharactersCantBecomeAParent() { // D3 [mutate]
        Species withFeature = persist(campaign.getId(), null, "Featured");
        Feature feature = new Feature(null, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName("Lucky");
        feature.setSpecies(withFeature);
        entityManager.persist(feature);
        withFeature.getFeatures().add(feature);

        Species linked = persist(campaign.getId(), null, "Linked");
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setLinkedSpecies(linked);
        entityManager.persist(character);
        entityManager.flush();

        ResponseEntity<?> first = service.createSpecies(campaign.getId(), dm.getId(), request("Sub A", withFeature.getId()));
        ResponseEntity<?> second = service.createSpecies(campaign.getId(), dm.getId(), request("Sub B", linked.getId()));

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void namesAreUniqueAcrossGlobalsAndTheCampaign() { // D5 [mutate]
        persist(null, null, "Elf");
        persist(campaign.getId(), null, "Goblin (Nox)");
        persist(otherCampaign.getId(), null, "Kenku (Other)");

        ResponseEntity<?> global = service.createSpecies(campaign.getId(), dm.getId(), request("  elf ", null));
        ResponseEntity<?> sameCampaign = service.createSpecies(campaign.getId(), dm.getId(), request("GOBLIN (NOX)", null));
        ResponseEntity<?> otherCampaignName = service.createSpecies(campaign.getId(), dm.getId(), request("Kenku (Other)", null));
        ResponseEntity<?> notNormalised = service.createSpecies(campaign.getId(), dm.getId(), request("Elf (Nox)", null));

        assertThat(global.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(global)).isEqualTo("Elf is an SRD species; use a different name, e.g. 'Elf (Homebrew)'");
        assertThat(sameCampaign.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(otherCampaignName.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(notNormalised.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void renameChecksNamesButMayKeepItsOwn() {
        Species species = persist(campaign.getId(), null, "Goblin (Nox)");
        persist(campaign.getId(), null, "Orc (Nox)");
        SpeciesRequestDTO keep = request("goblin (nox)", null);
        keep.setSizes(List.of());
        keep.setSpellcastingAbilities(List.of());
        SpeciesRequestDTO clash = request("Orc (Nox)", null);
        clash.setSizes(List.of());
        clash.setSpellcastingAbilities(List.of());

        assertThat(service.updateSpecies(campaign.getId(), dm.getId(), species.getId(), keep).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(service.updateSpecies(campaign.getId(), dm.getId(), species.getId(), clash).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updateRequiresBothLists() { // A5
        Species species = persist(campaign.getId(), null, "Goblin (Nox)");

        ResponseEntity<?> response = service.updateSpecies(campaign.getId(), dm.getId(), species.getId(),
                request("Goblin (Nox)", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("sizes and spellcastingAbilities are required; send [] for none");
    }

    @Test
    void globalSpeciesAreReadOnly() {
        Species global = persist(null, null, "Elf");
        SpeciesRequestDTO request = request("Elf 2", null);
        request.setSizes(List.of());
        request.setSpellcastingAbilities(List.of());

        assertThat(service.updateSpecies(campaign.getId(), dm.getId(), global.getId(), request).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteSpecies(campaign.getId(), dm.getId(), global.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteIsBlockedByLinkedCharactersAndBySubspecies() { // D12 [mutate]
        Species parent = persist(campaign.getId(), null, "Halfling (Nox)");
        Species child = persist(campaign.getId(), parent, "Lightfoot (Nox)");
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setLinkedSpecies(child);
        entityManager.persist(character);
        entityManager.flush();

        assertThat(service.deleteSpecies(campaign.getId(), dm.getId(), parent.getId()).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(service.deleteSpecies(campaign.getId(), dm.getId(), child.getId()).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void removingTheLastSubspeciesMakesTheParentALeafAgain() { // D3
        Species parent = persist(campaign.getId(), null, "Halfling (Nox)");
        Species child = persist(campaign.getId(), parent, "Lightfoot (Nox)");

        assertThat(service.deleteSpecies(campaign.getId(), dm.getId(), child.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        SpeciesDTO dto = (SpeciesDTO) service.getSpecies(campaign.getId(), dm.getId(), parent.getId()).getBody();
        assertThat(dto.isLeaf()).isTrue();
        assertThat(dto.getSubspecies()).isEmpty();
    }

    @Test
    void theTreeShowsGlobalsThenHomebrewAndOnlyVisibleSubspecies() { // A4
        Species globalParent = persist(null, null, "Halfling");
        persist(null, globalParent, "Stout Halfling");
        persist(campaign.getId(), globalParent, "Ghostwise (Nox)");
        persist(otherCampaign.getId(), globalParent, "Ghostwise (Other)");
        persist(campaign.getId(), null, "Goblin (Nox)");
        entityManager.clear();

        @SuppressWarnings("unchecked")
        List<SpeciesDTO> tree = (List<SpeciesDTO>) service.listTree(campaign.getId(), dm.getId()).getBody();

        assertThat(tree).extracting(SpeciesDTO::getName).containsExactly("Halfling", "Goblin (Nox)");
        assertThat(tree.get(0).isLeaf()).isFalse();
        assertThat(tree.get(0).getSubspecies()).extracting(SpeciesDTO::getName)
                .containsExactly("Stout Halfling", "Ghostwise (Nox)");
    }

    @Test
    void onlyTheDmMayUseTheRoutes() {
        assertThat(service.listTree(campaign.getId(), 999_999L).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private FeatureRequestDTO granted(String name, int level) {
        FeatureRequestDTO request = new FeatureRequestDTO();
        request.setKind(FeatureKind.GRANTED);
        request.setName(name);
        request.setLevel(level);
        request.setDescription("d");
        return request;
    }

    @Test
    void aLeafGetsFeaturesThroughTheSharedTree() {
        Species leaf = persist(campaign.getId(), null, "Goblin (Nox)");

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), leaf.getId(), granted("Nimble Escape", 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(((SpeciesDTO) response.getBody()).getFeatures()).extracting(FeatureDTO::getName)
                .containsExactly("Nimble Escape");
    }

    @Test
    void aParentGetsNoFeatures() { // D3 [mutate]
        Species parent = persist(campaign.getId(), null, "Halfling (Nox)");
        persist(campaign.getId(), parent, "Lightfoot (Nox)");

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), parent.getId(), granted("Lucky", 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("a parent species has no features; add them to one of its subspecies");
    }

    @Test
    void aSpeciesHasNoSubclassSelection() { // D7 [mutate]
        Species leaf = persist(campaign.getId(), null, "Goblin (Nox)");
        FeatureRequestDTO request = granted("Path", 3);
        request.setKind(FeatureKind.SUBCLASS_SELECTION);

        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), leaf.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("a species can't have a Subclass Selection feature");
    }

    // --- picked parts (BackgroundService's guards, shared through PickedPartGuards) ---

    private static FeatureRequestDTO choice(SelectionType type, int picks) {
        FeatureRequestDTO request = new FeatureRequestDTO();
        request.setKind(FeatureKind.CHOICE);
        request.setName("Pick");
        request.setLevel(1);
        request.setDescription("d");
        request.setSelectionType(type);
        request.setPickCounts(List.of(new PickCountRowDTO(1, picks)));
        return request;
    }

    private static FeatureRequestDTO languages(int picks, String... allowed) {
        FeatureRequestDTO request = choice(SelectionType.PROFICIENCY, picks);
        request.setProficiencyCategory(ProficiencyCategory.LANGUAGE);
        request.setAllowedValues(List.of(allowed));
        return request;
    }

    private Long addChoice(Species species, FeatureRequestDTO request) {
        ResponseEntity<?> response = service.addFeature(campaign.getId(), dm.getId(), species.getId(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        List<FeatureDTO> features = ((SpeciesDTO) response.getBody()).getFeatures();
        return features.get(features.size() - 1).getId();
    }

    private Character persistCharacter(Species species) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName("PC");
        character.setLinkedSpecies(species);
        entityManager.persist(character);
        return character;
    }

    private long pickCount() {
        return entityManager.getEntityManager().createQuery("SELECT count(p) FROM CharacterPick p", Long.class)
                .getSingleResult();
    }

    @Test
    void pickedPartsAreGuarded() {
        Species own = persist(campaign.getId(), null, "Goblin (Nox)");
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
        tools.setProficiencyCategory(ProficiencyCategory.TOOL);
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
        Species own = persist(campaign.getId(), null, "Goblin (Nox)");
        Long choiceId = addChoice(own, choice(SelectionType.OPTIONS, 1));
        OptionRequestDTO option = new OptionRequestDTO();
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
        FeatureRequestDTO skills = choice(SelectionType.PROFICIENCY, 1);
        skills.setProficiencyCategory(ProficiencyCategory.SKILL);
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

        FeatureRequestDTO narrowed = choice(SelectionType.PROFICIENCY, 1);
        narrowed.setProficiencyCategory(ProficiencyCategory.SKILL);
        narrowed.setAllowedSkillIds(List.of(religion.getId()));
        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), skillChoiceId, narrowed)
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        entityManager.flush();
        assertThat(pickCount()).isEqualTo(2);
    }

    // A species choice counts at the character's total level (all class entries).
    @Test
    void theTotalLevelIsTheSpeciesBasis() {
        Species own = persist(campaign.getId(), null, "Goblin (Nox)");
        Long languageId = addChoice(own, languages(2, "ELVISH", "DWARVISH"));
        Feature languageChoice = entityManager.find(Feature.class, languageId);
        Character character = persistCharacter(own);
        for (int level : new int[] {2, 1}) {
            org.wolvitor.CharacterSheet.entities.Class entry = new org.wolvitor.CharacterSheet.entities.Class();
            entry.setCharacter(character);
            entry.setName("Entry " + level);
            entry.setLevel(level);
            entityManager.persist(entry);
            character.getClasses().add(entry);
        }
        character.getPicks().add(CharacterPick.value(character, languageChoice, "ELVISH"));
        character.getPicks().add(CharacterPick.value(character, languageChoice, "DWARVISH"));
        entityManager.flush();

        FeatureRequestDTO later = languages(2, "ELVISH", "DWARVISH");
        later.setPickCounts(List.of(new PickCountRowDTO(1, 1), new PickCountRowDTO(4, 2)));
        assertThat(message(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId, later)))
                .isEqualTo("a character made 2 picks for 'Pick'; it can't allow fewer");

        FeatureRequestDTO raised = languages(2, "ELVISH", "DWARVISH");
        raised.setLevel(4);
        raised.setPickCounts(List.of(new PickCountRowDTO(4, 2)));
        assertThat(message(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId, raised)))
                .isEqualTo("a level 3 character picked 'Pick'; it can't move above level 3");

        // Level 3 is in effect: a row there is fine.
        FeatureRequestDTO atThree = languages(2, "ELVISH", "DWARVISH");
        atThree.setLevel(3);
        atThree.setPickCounts(List.of(new PickCountRowDTO(3, 2)));
        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId, atThree).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void anUnpickedPartCanStillGoOrNarrow() {
        Species own = persist(campaign.getId(), null, "Goblin (Nox)");
        Long languageId = addChoice(own, languages(2, "ELVISH", "DWARVISH"));

        assertThat(service.editFeature(campaign.getId(), dm.getId(), own.getId(), languageId,
                languages(1, "GIANT")).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(service.removeFeature(campaign.getId(), dm.getId(), own.getId(), languageId).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void aGlobalSpeciesTreeIsNotWritable() {
        Species global = persist(null, null, "Elf");

        assertThat(service.addFeature(campaign.getId(), dm.getId(), global.getId(), granted("Trance", 1)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

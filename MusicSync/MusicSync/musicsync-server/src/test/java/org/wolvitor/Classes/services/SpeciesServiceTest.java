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
import org.wolvitor.Classes.entities.Feature;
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
        SubclassCatalog.class})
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
                null, null, true, null));
        Campaign seeded = entityManager.persist(new Campaign("Subclass Service Campaign", "code-ss-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Subclass Service Campaign", false)));
        campaign = seeded;

        User otherDm = entityManager.persist(new User(null, "Other DM", "other-dm@subclass-service.invalid",
                null, null, true, null));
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

    @Test
    void aGlobalSpeciesTreeIsNotWritable() {
        Species global = persist(null, null, "Elf");

        assertThat(service.addFeature(campaign.getId(), dm.getId(), global.getId(), granted("Trance", 1)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

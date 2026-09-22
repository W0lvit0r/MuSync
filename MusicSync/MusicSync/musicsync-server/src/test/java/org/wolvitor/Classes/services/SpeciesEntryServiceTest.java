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
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Species.SpeciesEntryDTO;
import org.wolvitor.dtos.Species.SpeciesEntryRequestDTO;
import org.wolvitor.enums.Ability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// SpeciesEntryService: the DM species-entries assignment route (species
// D9-D11), built on SpeciesCatalog's visibility/leaf rules and SpeciesLinker.
@DataJpaTest
@Import({SpeciesEntryService.class, SpeciesCatalog.class, SpeciesLinker.class})
class SpeciesEntryServiceTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private SpeciesEntryService service;

    private User dm;
    private Campaign campaign;
    private Campaign otherCampaign;

    @BeforeEach
    void seedCampaigns() {
        dm = entityManager.persist(new User(null, "DM", "dm@species-entry-service.invalid",
                null, null, true, null));
        Campaign seeded = entityManager.persist(new Campaign("Species Entry Service Campaign", "code-se-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Species Entry Service Campaign", false)));
        campaign = seeded;

        User otherDm = entityManager.persist(new User(null, "Other DM", "other-dm@species-entry-service.invalid",
                null, null, true, null));
        otherCampaign = entityManager.persist(new Campaign("Other Campaign", "code-se-2",
                new ArrayList<>(List.of(otherDm)), otherDm, Collections.emptyList(),
                new SettingsEntity(null, "Other Campaign", false)));
    }

    private Character persistCharacter(Long campaignId, String name) {
        Character character = new Character();
        character.setCampaignId(campaignId);
        character.setName(name);
        character.setSpecies("Lightfoot Halfling");
        character.setWisdom(15);
        entityManager.persist(character);
        return character;
    }

    private Species persistSpecies(Long campaignId, Species parent, String name) {
        Species species = new Species(null, campaignId, parent, name);
        species.getSpellcastingAbilities().add(Ability.WIS);
        entityManager.persist(species);
        if (parent != null) {
            parent.getSubspecies().add(species);
        }
        entityManager.flush();
        return species;
    }

    private static SpeciesEntryRequestDTO link(Long speciesId) {
        SpeciesEntryRequestDTO request = new SpeciesEntryRequestDTO();
        request.setSpeciesId(speciesId);
        return request;
    }

    @Test
    void linksALeafAndChoosesTheAbility() {
        Character character = persistCharacter(campaign.getId(), "Pip");
        Species leaf = persistSpecies(campaign.getId(), null, "Lightfoot (Nox)");

        ResponseEntity<?> response = service.assign(campaign.getId(), dm.getId(), character.getId(), link(leaf.getId()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SpeciesEntryDTO dto = (SpeciesEntryDTO) response.getBody();
        assertThat(dto.getSpeciesId()).isEqualTo(leaf.getId());
        assertThat(dto.getLinkedSpeciesName()).isEqualTo("Lightfoot (Nox)");
        assertThat(dto.getSpecies()).isEqualTo("Lightfoot Halfling");
        assertThat(dto.getSpeciesSpellcastingAbility()).isEqualTo(Ability.WIS);
    }

    @Test
    void aParentCantBeLinked() { // D3 [mutate]
        Character character = persistCharacter(campaign.getId(), "Pip");
        Species parent = persistSpecies(campaign.getId(), null, "Halfling (Nox)");
        persistSpecies(campaign.getId(), parent, "Lightfoot (Nox)");

        ResponseEntity<?> response = service.assign(campaign.getId(), dm.getId(), character.getId(), link(parent.getId()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void anotherCampaignsSpeciesOrCharacterIsRejected() { // D9
        Character character = persistCharacter(campaign.getId(), "Pip");
        Species foreign = persistSpecies(otherCampaign.getId(), null, "Foreign");
        Character foreignCharacter = persistCharacter(otherCampaign.getId(), "Other");
        Species leaf = persistSpecies(campaign.getId(), null, "Goblin (Nox)");

        assertThat(service.assign(campaign.getId(), dm.getId(), character.getId(), link(foreign.getId())).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(service.assign(campaign.getId(), dm.getId(), foreignCharacter.getId(), link(leaf.getId())).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void nullUnlinks() {
        Character character = persistCharacter(campaign.getId(), "Pip");
        Species leaf = persistSpecies(campaign.getId(), null, "Goblin (Nox)");
        service.assign(campaign.getId(), dm.getId(), character.getId(), link(leaf.getId()));

        SpeciesEntryDTO dto = (SpeciesEntryDTO) service.assign(campaign.getId(), dm.getId(), character.getId(), link(null)).getBody();

        assertThat(dto.getSpeciesId()).isNull();
        assertThat(dto.getSpeciesSpellcastingAbility()).isNull();
        assertThat(dto.getSpecies()).isEqualTo("Lightfoot Halfling");
    }

    @Test
    void listsTheCampaignsCharactersOnlyAndOnlyForTheDm() {
        persistCharacter(campaign.getId(), "Pip");
        persistCharacter(otherCampaign.getId(), "Other");

        @SuppressWarnings("unchecked")
        List<SpeciesEntryDTO> entries = (List<SpeciesEntryDTO>) service.list(campaign.getId(), dm.getId()).getBody();

        assertThat(entries).extracting(SpeciesEntryDTO::getCharacterName).containsExactly("Pip");
        assertThat(service.list(campaign.getId(), 999_999L).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}

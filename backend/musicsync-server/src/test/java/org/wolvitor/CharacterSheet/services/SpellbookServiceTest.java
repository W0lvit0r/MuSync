package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// The route's guard (spells-views D1): the character must be in the campaign
// named in the path, and only its owner OR the campaign's DM reads it. The
// refusal tests are the ones that matter -- a guard widened from "owner" to
// "owner or DM" that overshoots into "any member" passes every happy path.
//
// CharacterInventoryService is the REAL one over mocked repositories, so the
// guard under test is the real CharacterAccess.isOwner/isDm, not a stub.
@ExtendWith(MockitoExtension.class)
class SpellbookServiceTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long CHARACTER_ID = 7L;
    private static final long OWNER_ID = 5L;
    private static final long DM_ID = 99L;
    private static final long OTHER_PLAYER_ID = 6L;
    private static final long CO_OWNER_ID = 8L;

    @Mock
    private InventoryItemRepository inventoryItemRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SpellbookAssembler assembler;

    private final User dm = user(DM_ID, "DM");

    private SpellbookService service() {
        return new SpellbookService(new CharacterInventoryService(inventoryItemRepository, catalogItemRepository,
                campaignRepository, characterRepository, userRepository), assembler);
    }

    private static User user(long id, String name) {
        return new User(id, name, name + "@example.invalid", null, null, true, null, null);
    }

    // Every one of these users is a campaign MEMBER, and CO_OWNER_ID is a
    // co-owner too -- so an isMember- or co-owner-based guard would admit
    // them, and only the owner-or-DM guard refuses them.
    private void givenCampaign() {
        User owner = user(OWNER_ID, "Owner");
        User otherPlayer = user(OTHER_PLAYER_ID, "Other");
        User coOwner = user(CO_OWNER_ID, "CoOwner");
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(new Campaign(CAMPAIGN_ID,
                "Test Campaign", "code", List.of(dm, owner, otherPlayer, coOwner), dm, List.of(coOwner), null)));
    }

    private Character givenCharacter(long campaignId) {
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(campaignId);
        character.setOwnerId(OWNER_ID);
        when(characterRepository.findById(CHARACTER_ID)).thenReturn(Optional.of(character));
        return character;
    }

    @Test
    void aCharacterInAnotherCampaignIsNotFound() {
        givenCampaign();
        givenCharacter(2L);

        ResponseEntity<?> response = service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, OWNER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(assembler, never()).assemble(any(), any());
    }

    // The DM of the campaign in the URL is nobody's DM for a character of
    // ANOTHER campaign: putting campaign A's id in the path must not let A's
    // DM read campaign B's characters. Pinned because the campaign filter
    // (in CharacterInventoryService.findCharacter) is what stops it, and a
    // refactor that checked DM status before or apart from that filter
    // would pass every owner-only wrong-campaign test.
    @Test
    void theUrlCampaignsDmCannotReadACharacterOfAnotherCampaign() {
        givenCampaign();
        givenCharacter(2L);

        ResponseEntity<?> response = service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(assembler);
    }

    @Test
    void anUnknownCharacterIsNotFound() {
        givenCampaign();
        when(characterRepository.findById(CHARACTER_ID)).thenReturn(Optional.empty());

        assertThat(service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, OWNER_ID).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void anUnknownCampaignIsNotFound() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.empty());

        assertThat(service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, OWNER_ID).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void aCampaignMemberWhoIsNeitherOwnerNorDmIsForbidden() {
        givenCampaign();
        givenCharacter(CAMPAIGN_ID);

        ResponseEntity<?> response = service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, OTHER_PLAYER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "only the character's owner or the campaign's DM can view this character's spellbook"));
        verify(assembler, never()).assemble(any(), any());
    }

    // A co-owner is not the DM under CampaignAuthUtils.isDungeonMaster.
    @Test
    void aCoOwnerWhoIsNotTheCampaignOwnerIsForbidden() {
        givenCampaign();
        givenCharacter(CAMPAIGN_ID);

        ResponseEntity<?> response = service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, CO_OWNER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(assembler, never()).assemble(any(), any());
    }

    @Test
    void theOwnerGetsTheAssembledSpellbook() {
        givenCampaign();
        Character character = givenCharacter(CAMPAIGN_ID);
        SpellbookDTO book = new SpellbookDTO();
        when(assembler.assemble(character, dm)).thenReturn(book);

        ResponseEntity<?> response = service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, OWNER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(book);
    }

    // The DM is admitted, and the assembler is handed the DM already loaded
    // with the campaign -- the one editor the trail can name for free.
    @Test
    void theDmGetsTheAssembledSpellbook() {
        givenCampaign();
        Character character = givenCharacter(CAMPAIGN_ID);
        SpellbookDTO book = new SpellbookDTO();
        when(assembler.assemble(character, dm)).thenReturn(book);

        ResponseEntity<?> response = service().getSpellbook(CAMPAIGN_ID, CHARACTER_ID, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(book);
    }
}

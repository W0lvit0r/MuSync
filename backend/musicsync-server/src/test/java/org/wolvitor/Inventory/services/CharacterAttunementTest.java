package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Inventory.AttunementRequestDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterAttunementTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long DM_ID = 99L;
    private static final long OWNER_ID = 5L;
    private static final long OTHER_PLAYER_ID = 6L;
    private static final long CHARACTER_ID = 7L;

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

    @InjectMocks
    private CharacterInventoryService service;

    private void givenCampaignAndLockedCharacter() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
    }

    private static CatalogItem item(boolean attunable) {
        CatalogItem item = new CatalogItem(21L, attunable ? "Ring" : "Torch", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        item.setAttunable(attunable);
        return item;
    }

    private InventoryItem givenEntry(long id, boolean attunable, boolean attuned) {
        InventoryItem entry = new InventoryItem(id, CAMPAIGN_ID, OWNER_ID, item(attunable), 1);
        entry.setCharacterId(CHARACTER_ID);
        entry.setStackable(!attunable);
        entry.setAttuned(attuned);
        when(inventoryItemRepository.findById(id)).thenReturn(Optional.of(entry));
        return entry;
    }

    private ResponseEntity<?> attune(long userId, long entryId, Boolean attuned) {
        return service.setAttunement(CAMPAIGN_ID, userId, CHARACTER_ID, entryId, new AttunementRequestDTO(attuned));
    }

    @Test
    void ownerAndDmAttuneWhileSlotsAreFree() {
        givenCampaignAndLockedCharacter();
        InventoryItem first = givenEntry(30L, true, false);
        InventoryItem second = givenEntry(31L, true, false);
        when(inventoryItemRepository.countByCharacterIdAndAttunedTrue(CHARACTER_ID)).thenReturn(2L);

        assertThat(attune(OWNER_ID, 30L, true).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(attune(DM_ID, 31L, true).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(first.isAttuned()).isTrue();
        assertThat(second.isAttuned()).isTrue();
        verify(characterRepository, never()).findById(any());
    }

    @Test
    void aFourthAttunementIsRejected() {
        givenCampaignAndLockedCharacter();
        InventoryItem entry = givenEntry(30L, true, false);
        when(inventoryItemRepository.countByCharacterIdAndAttunedTrue(CHARACTER_ID)).thenReturn(3L);

        ResponseEntity<?> response = attune(OWNER_ID, 30L, true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "A character can be attuned to at most 3 items."));
        assertThat(entry.isAttuned()).isFalse();
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    void reAttuningAnAttunedEntryIsFineEvenAtTheLimit() {
        givenCampaignAndLockedCharacter();
        givenEntry(30L, true, true);

        assertThat(attune(OWNER_ID, 30L, true).getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(inventoryItemRepository, never()).countByCharacterIdAndAttunedTrue(any());
    }

    @Test
    void unattuningAlwaysWorks() {
        givenCampaignAndLockedCharacter();
        InventoryItem entry = givenEntry(30L, true, true);

        assertThat(attune(OWNER_ID, 30L, false).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entry.isAttuned()).isFalse();
        verify(inventoryItemRepository).save(entry);
    }

    @Test
    void nonAttunableItemsCantBeAttuned() {
        givenCampaignAndLockedCharacter();
        givenEntry(30L, false, false);

        ResponseEntity<?> response = attune(OWNER_ID, 30L, true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "this item can't be attuned"));
    }

    @Test
    void rejectsStrangersMissingValuesAndForeignEntries() {
        givenCampaignAndLockedCharacter();

        assertThat(attune(OTHER_PLAYER_ID, 30L, true).getBody())
                .isEqualTo(Map.of("message", "only the character's owner or the campaign's DM can change attunement"));
        assertThat(attune(OWNER_ID, 30L, null).getBody()).isEqualTo(Map.of("message", "attuned is required"));

        when(inventoryItemRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(attune(OWNER_ID, 404L, true).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        InventoryItem party = new InventoryItem(40L, CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, item(true), 1);
        when(inventoryItemRepository.findById(40L)).thenReturn(Optional.of(party));
        ResponseEntity<?> partyResponse = attune(OWNER_ID, 40L, true);
        assertThat(partyResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(partyResponse.getBody()).isEqualTo(Map.of("message", "party inventory entries can't be attuned"));

        InventoryItem otherCampaign = new InventoryItem(41L, 2L, OWNER_ID, item(true), 1);
        otherCampaign.setCharacterId(CHARACTER_ID);
        when(inventoryItemRepository.findById(41L)).thenReturn(Optional.of(otherCampaign));
        assertThat(attune(OWNER_ID, 41L, true).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        InventoryItem otherCharacter = new InventoryItem(42L, CAMPAIGN_ID, OWNER_ID, item(true), 1);
        otherCharacter.setCharacterId(8L);
        when(inventoryItemRepository.findById(42L)).thenReturn(Optional.of(otherCharacter));
        assertThat(attune(OWNER_ID, 42L, true).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    void unknownCampaignOrCharacterIs404() {
        when(campaignRepository.findById(2L)).thenReturn(Optional.empty());
        assertThat(service.setAttunement(2L, OWNER_ID, CHARACTER_ID, 30L, new AttunementRequestDTO(true)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        when(characterRepository.findByIdForUpdate(404L)).thenReturn(Optional.empty());
        assertThat(service.setAttunement(CAMPAIGN_ID, OWNER_ID, 404L, 30L, new AttunementRequestDTO(true)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}

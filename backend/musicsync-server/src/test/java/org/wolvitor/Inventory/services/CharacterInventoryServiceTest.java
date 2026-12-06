package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryCharacterDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.dtos.Inventory.InventoryQuantityRequestDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterInventoryServiceTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long DM_ID = 99L;
    private static final long OWNER_ID = 5L;
    private static final long OTHER_PLAYER_ID = 6L;
    private static final long OUTSIDER_ID = 42L;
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

    private static User user(long id, String name) {
        return new User(id, name, name + "@example.invalid", null, null, true, null, null);
    }

    private void givenCampaign() {
        User dm = user(DM_ID, "DM");
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(new Campaign(CAMPAIGN_ID, "Test Campaign",
                "code", List.of(dm, user(OWNER_ID, "Owner"), user(OTHER_PLAYER_ID, "Other")), dm, List.of(), null)));
    }

    private static Character character(long id, long campaignId, long ownerId, String name) {
        Character character = new Character();
        character.setId(id);
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);
        character.setName(name);
        return character;
    }

    // Read paths look the character up without a lock.
    private void givenCharacter() {
        when(characterRepository.findById(CHARACTER_ID))
                .thenReturn(Optional.of(character(CHARACTER_ID, CAMPAIGN_ID, OWNER_ID, "Ivy")));
    }

    // Every inventory change locks the character row (SELECT ... FOR UPDATE).
    private void givenLockedCharacter() {
        when(characterRepository.findByIdForUpdate(CHARACTER_ID))
                .thenReturn(Optional.of(character(CHARACTER_ID, CAMPAIGN_ID, OWNER_ID, "Ivy")));
    }

    private static CatalogItem torch() {
        return new CatalogItem(20L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);
    }

    private static CatalogItem ring() {
        CatalogItem ring = new CatalogItem(21L, "Ring of Warning", null, ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 0.1);
        ring.setAttunable(true);
        ring.setCampaignId(CAMPAIGN_ID);
        return ring;
    }

    private static InventoryItem entry(long id, CatalogItem item, int quantity) {
        InventoryItem entry = new InventoryItem(id, CAMPAIGN_ID, OWNER_ID, item, quantity);
        entry.setCharacterId(CHARACTER_ID);
        entry.setStackable(!item.isAttunable());
        return entry;
    }

    private void givenSaveReturnsItsArgument() {
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @SuppressWarnings("unchecked")
    private static List<InventoryItemDTO> body(ResponseEntity<?> response) {
        return (List<InventoryItemDTO>) response.getBody();
    }

    // --- character picker ---

    @Test
    void theDmSeesEveryCharacterAndPlayersOnlyTheirOwn() {
        givenCampaign();
        Character ivy = character(CHARACTER_ID, CAMPAIGN_ID, OWNER_ID, "Ivy");
        Character gordon = character(8L, CAMPAIGN_ID, OTHER_PLAYER_ID, "Gordon");
        when(characterRepository.findByCampaignIdOrderByIdAsc(CAMPAIGN_ID)).thenReturn(List.of(ivy, gordon));
        when(characterRepository.findByCampaignIdAndOwnerIdOrderByIdAsc(CAMPAIGN_ID, OWNER_ID)).thenReturn(List.of(ivy));
        when(userRepository.findAllById(any())).thenReturn(List.of(user(OWNER_ID, "Owner"), user(OTHER_PLAYER_ID, "Other")));

        @SuppressWarnings("unchecked")
        List<InventoryCharacterDTO> forDm = (List<InventoryCharacterDTO>) service.listInventoryCharacters(CAMPAIGN_ID, DM_ID).getBody();
        @SuppressWarnings("unchecked")
        List<InventoryCharacterDTO> forOwner = (List<InventoryCharacterDTO>) service.listInventoryCharacters(CAMPAIGN_ID, OWNER_ID).getBody();

        assertThat(forDm).extracting(InventoryCharacterDTO::getName).containsExactly("Ivy", "Gordon");
        assertThat(forDm.get(1).getOwnerName()).isEqualTo("Other");
        assertThat(forOwner).singleElement().satisfies(dto -> {
            assertThat(dto.getCharacterId()).isEqualTo(CHARACTER_ID);
            assertThat(dto.getOwnerId()).isEqualTo(OWNER_ID);
            assertThat(dto.getOwnerName()).isEqualTo("Owner");
        });
    }

    @Test
    void thePickerToleratesAnOwnerWithNoName() {
        givenCampaign();
        Character ivy = character(CHARACTER_ID, CAMPAIGN_ID, OWNER_ID, "Ivy");
        when(characterRepository.findByCampaignIdOrderByIdAsc(CAMPAIGN_ID)).thenReturn(List.of(ivy));
        when(userRepository.findAllById(any()))
                .thenReturn(List.of(new User(OWNER_ID, null, "owner@example.invalid", null, null, true, null, null)));

        ResponseEntity<?> response = service.listInventoryCharacters(CAMPAIGN_ID, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<InventoryCharacterDTO> characters = (List<InventoryCharacterDTO>) response.getBody();
        assertThat(characters).singleElement().satisfies(dto -> assertThat(dto.getOwnerName()).isNull());
    }

    @Test
    void thePickerNeedsAMember() {
        when(campaignRepository.findById(2L)).thenReturn(Optional.empty());
        assertThat(service.listInventoryCharacters(2L, DM_ID).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        givenCampaign();
        ResponseEntity<?> response = service.listInventoryCharacters(CAMPAIGN_ID, OUTSIDER_ID);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "only members of this campaign can view its inventories"));
    }

    // --- view ---

    @Test
    void ownerAndDmSeeTheInventory() {
        givenCampaign();
        givenCharacter();
        InventoryItem torches = entry(30L, torch(), 5);
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(torches));

        List<InventoryItemDTO> forOwner = body(service.getCharacterInventory(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));
        List<InventoryItemDTO> forDm = body(service.getCharacterInventory(CAMPAIGN_ID, DM_ID, CHARACTER_ID));

        assertThat(forOwner).singleElement().satisfies(dto -> {
            assertThat(dto.getId()).isEqualTo(30L);
            assertThat(dto.getCharacterId()).isEqualTo(CHARACTER_ID);
            assertThat(dto.getUserId()).isEqualTo(OWNER_ID);
            assertThat(dto.getQuantity()).isEqualTo(5);
            assertThat(dto.isAttuned()).isFalse();
            assertThat(dto.getCatalogItem().getName()).isEqualTo("Torch");
        });
        assertThat(forDm).hasSize(1);
    }

    @Test
    void viewRejectsOtherPlayersAndUnknownOrForeignCharacters() {
        givenCampaign();
        givenCharacter();
        ResponseEntity<?> other = service.getCharacterInventory(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID);
        assertThat(other.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(other.getBody()).isEqualTo(Map.of("message", "only the character's owner or the campaign's DM can view this inventory"));

        when(characterRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(service.getCharacterInventory(CAMPAIGN_ID, DM_ID, 404L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        when(characterRepository.findById(8L)).thenReturn(Optional.of(character(8L, 2L, OWNER_ID, "Elsewhere")));
        assertThat(service.getCharacterInventory(CAMPAIGN_ID, OWNER_ID, 8L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- add ---

    @Test
    void addingAStackableItemGrowsTheExistingStack() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem torches = entry(30L, torch(), 5);
        when(catalogItemRepository.findById(20L)).thenReturn(Optional.of(torch()));
        when(inventoryItemRepository.findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(CHARACTER_ID, 20L))
                .thenReturn(Optional.of(torches));
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(torches));

        ResponseEntity<?> response = service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(20L, 3));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(torches.getQuantity()).isEqualTo(8);
        assertThat(body(response)).hasSize(1);
    }

    @Test
    void addingANewStackableItemCreatesAStackForTheCharacter() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(20L)).thenReturn(Optional.of(torch()));
        when(inventoryItemRepository.findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(CHARACTER_ID, 20L))
                .thenReturn(Optional.empty());

        service.addItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(20L, 3));

        ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository).save(saved.capture());
        assertThat(saved.getValue().getCharacterId()).isEqualTo(CHARACTER_ID);
        assertThat(saved.getValue().getUserId()).isEqualTo(OWNER_ID);
        assertThat(saved.getValue().getCampaignId()).isEqualTo(CAMPAIGN_ID);
        assertThat(saved.getValue().getQuantity()).isEqualTo(3);
        assertThat(saved.getValue().isStackable()).isTrue();
    }

    @Test
    void addingAnAttunableItemCreatesOneEntryPerCopy() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(21L)).thenReturn(Optional.of(ring()));

        service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(21L, 2));

        ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).allSatisfy(copy -> {
            assertThat(copy.getQuantity()).isEqualTo(1);
            assertThat(copy.isStackable()).isFalse();
            assertThat(copy.isAttuned()).isFalse();
            assertThat(copy.getCharacterId()).isEqualTo(CHARACTER_ID);
        });
        verify(inventoryItemRepository, never()).findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(any(), any());
    }

    @Test
    void addRejectsBadRequestsAndInvisibleItems() {
        givenCampaign();
        givenLockedCharacter();

        assertThat(service.addItem(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(20L, 1)).getBody())
                .isEqualTo(Map.of("message", "only the character's owner or the campaign's DM can add items to this inventory"));
        assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(null, 1)).getBody())
                .isEqualTo(Map.of("message", "catalogItemId is required"));
        assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(20L, 0)).getBody())
                .isEqualTo(Map.of("message", "quantity must be at least 1"));
        assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(20L, null)).getBody())
                .isEqualTo(Map.of("message", "quantity must be at least 1"));

        CatalogItem foreign = ring();
        foreign.setCampaignId(2L);
        when(catalogItemRepository.findById(21L)).thenReturn(Optional.of(foreign));
        assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(21L, 1)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        when(catalogItemRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(404L, 1)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    void tooManyCopiesAtOnceAreRejected() {
        givenCampaign();
        givenLockedCharacter();
        when(catalogItemRepository.findById(21L)).thenReturn(Optional.of(ring()));

        ResponseEntity<?> response = service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(21L, 21));

        assertThat(response.getBody()).isEqualTo(Map.of("message", "at most 20 copies of an attunable item can be added at once"));
        verify(inventoryItemRepository, never()).save(any());
    }

    // --- remove ---

    @Test
    void theDmRemovesPiecesAndEmptyEntriesDisappear() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem torches = entry(30L, torch(), 5);
        InventoryItem ringCopy = entry(31L, ring(), 1);
        ringCopy.setAttuned(true);
        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(torches));
        when(inventoryItemRepository.findById(31L)).thenReturn(Optional.of(ringCopy));

        service.removeItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(2));
        service.removeItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 31L, new InventoryQuantityRequestDTO(1));

        assertThat(torches.getQuantity()).isEqualTo(3);
        verify(inventoryItemRepository).delete(ringCopy);
    }

    @Test
    void removeRejectsNonDmsForeignEntriesAndTooLargeQuantities() {
        givenCampaign();
        givenLockedCharacter();
        assertThat(service.removeItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(1)).getBody())
                .isEqualTo(Map.of("message", "only the campaign's DM can remove items from a character's inventory"));
        assertThat(service.removeItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(0)).getBody())
                .isEqualTo(Map.of("message", "quantity must be at least 1"));

        InventoryItem otherCharactersEntry = entry(32L, torch(), 5);
        otherCharactersEntry.setCharacterId(8L);
        when(inventoryItemRepository.findById(32L)).thenReturn(Optional.of(otherCharactersEntry));
        assertThat(service.removeItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 32L, new InventoryQuantityRequestDTO(1)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(entry(30L, torch(), 2)));
        ResponseEntity<?> response = service.removeItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(3));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "insufficient quantity held"));
        verify(inventoryItemRepository, never()).delete(any());
    }

    // --- move to party ---

    @Test
    void movingPartOfAStackAddsToThePartyStack() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem torches = entry(30L, torch(), 5);
        InventoryItem partyTorches = new InventoryItem(40L, CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, torch(), 1);
        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(torches));
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 20L)).thenReturn(Optional.of(partyTorches));

        ResponseEntity<?> response = service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(2));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(torches.getQuantity()).isEqualTo(3);
        assertThat(partyTorches.getQuantity()).isEqualTo(3);
    }

    @Test
    void movingAWholeStackCreatesThePartyStackAndDeletesTheEntry() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem torches = entry(30L, torch(), 2);
        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(torches));
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 20L)).thenReturn(Optional.empty());

        service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(2));

        verify(inventoryItemRepository).delete(torches);
        ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(InventoryItem.PARTY_USER_ID);
        assertThat(saved.getValue().getCharacterId()).isNull();
        assertThat(saved.getValue().getQuantity()).isEqualTo(2);
        assertThat(saved.getValue().isStackable()).isTrue();
    }

    @Test
    void anAttunedCopyMovesAsItIsAndLosesItsAttunement() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem ringCopy = entry(31L, ring(), 1);
        ringCopy.setAttuned(true);
        when(inventoryItemRepository.findById(31L)).thenReturn(Optional.of(ringCopy));

        service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 31L, new InventoryQuantityRequestDTO(1));

        assertThat(ringCopy.getCharacterId()).isNull();
        assertThat(ringCopy.getUserId()).isEqualTo(InventoryItem.PARTY_USER_ID);
        assertThat(ringCopy.isAttuned()).isFalse();
        verify(inventoryItemRepository).save(ringCopy);
        verify(inventoryItemRepository, never()).delete(any());
    }

    // Part C2: a background's row and the party. No route moves a row from the
    // party to a character, so this pins the only crossing there is: what
    // reaches the party is an unflagged party stack, whatever was flagged.
    @Test
    void aPartialMoveLeavesAnUnflaggedPartyStack() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem incense = entry(30L, torch(), 5);
        incense.setFromBackground(true);
        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(incense));
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 20L)).thenReturn(Optional.empty());

        service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(2));

        assertThat(incense.getQuantity()).isEqualTo(3);
        assertThat(incense.isFromBackground()).isTrue();
        ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository, org.mockito.Mockito.times(2)).save(saved.capture());
        InventoryItem party = saved.getAllValues().get(1);
        assertThat(party.getUserId()).isEqualTo(InventoryItem.PARTY_USER_ID);
        assertThat(party.getQuantity()).isEqualTo(2);
        assertThat(party.isFromBackground()).isFalse();
    }

    @Test
    void aMovedSingleCopyLosesTheFlag() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        InventoryItem ringCopy = entry(31L, ring(), 1);
        ringCopy.setFromBackground(true);
        when(inventoryItemRepository.findById(31L)).thenReturn(Optional.of(ringCopy));

        service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 31L, new InventoryQuantityRequestDTO(1));

        assertThat(ringCopy.getCharacterId()).isNull();
        assertThat(ringCopy.isFromBackground()).isFalse();
    }

    @Test
    void onlyTheOwnerMovesItemsToTheParty() {
        givenCampaign();
        givenLockedCharacter();

        assertThat(service.moveToParty(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(1)).getBody())
                .isEqualTo(Map.of("message", "only the character's owner can move items to the party inventory"));

        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(entry(30L, torch(), 1)));
        assertThat(service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(2)).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    // --- locking ---

    @Test
    void everyInventoryChangeLocksTheCharacterRow() {
        givenCampaign();
        givenLockedCharacter();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(20L)).thenReturn(Optional.of(torch()));
        when(inventoryItemRepository.findById(30L)).thenReturn(Optional.of(entry(30L, torch(), 5)));

        assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, new AddInventoryItemRequestDTO(20L, 1))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(service.removeItem(CAMPAIGN_ID, DM_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(1))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(service.moveToParty(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, 30L, new InventoryQuantityRequestDTO(1))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        verify(characterRepository, times(3)).findByIdForUpdate(CHARACTER_ID);
        verify(characterRepository, never()).findById(any());
    }

    @Test
    void inventoryChangesAnswer404ForUnknownOrForeignCharactersThroughTheLockedLookup() {
        givenCampaign();
        when(characterRepository.findByIdForUpdate(404L)).thenReturn(Optional.empty());
        when(characterRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(character(8L, 2L, OWNER_ID, "Elsewhere")));

        for (long characterId : new long[]{404L, 8L}) {
            assertThat(service.addItem(CAMPAIGN_ID, OWNER_ID, characterId, new AddInventoryItemRequestDTO(20L, 1))
                    .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(service.removeItem(CAMPAIGN_ID, DM_ID, characterId, 30L, new InventoryQuantityRequestDTO(1))
                    .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(service.moveToParty(CAMPAIGN_ID, OWNER_ID, characterId, 30L, new InventoryQuantityRequestDTO(1))
                    .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
        verify(characterRepository, never()).findById(any());
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    void readingTheInventoryDoesNotLockTheCharacter() {
        givenCampaign();
        givenCharacter();

        service.getCharacterInventory(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID);

        verify(characterRepository, never()).findByIdForUpdate(any());
    }

    // --- party ---

    @Test
    void membersSeeThePartyInventory() {
        givenCampaign();
        InventoryItem partyTorches = new InventoryItem(40L, CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, torch(), 3);
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCharacterIdIsNullOrderByIdAsc(CAMPAIGN_ID, InventoryItem.PARTY_USER_ID))
                .thenReturn(List.of(partyTorches));

        List<InventoryItemDTO> items = body(service.getPartyInventory(CAMPAIGN_ID, OTHER_PLAYER_ID));

        assertThat(items).singleElement().satisfies(dto -> {
            assertThat(dto.getUserId()).isEqualTo(InventoryItem.PARTY_USER_ID);
            assertThat(dto.getCharacterId()).isNull();
        });
        ResponseEntity<?> outsider = service.getPartyInventory(CAMPAIGN_ID, OUTSIDER_ID);
        assertThat(outsider.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(outsider.getBody()).isEqualTo(Map.of("message", "only members of this campaign can view the party inventory"));
    }
}

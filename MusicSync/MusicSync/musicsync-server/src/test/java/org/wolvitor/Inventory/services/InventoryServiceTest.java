package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO;
import org.wolvitor.dtos.Inventory.RemoveInventoryItemRequestDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private CatalogItemRepository catalogItemRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @InjectMocks
    private InventoryService inventoryService;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private CatalogItem sword() {
        return new CatalogItem(1L, "Longsword", "A basic steel longsword.", ItemType.GEAR, Rarity.COMMON, 3.0);
    }

    // --- getInventory ---

    @Test
    void getInventoryPartyIsOpenToAnyRequester() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(inventoryItemRepository.findByCampaignIdAndUserId(1L, InventoryItem.PARTY_USER_ID))
                .thenReturn(List.of(new InventoryItem(10L, 1L, InventoryItem.PARTY_USER_ID, sword(), 2)));

        ResponseEntity<?> response = inventoryService.getInventory(1L, InventoryItem.PARTY_USER_ID, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).hasSize(1);
    }

    @Test
    void getInventorySelfIsAllowed() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(inventoryItemRepository.findByCampaignIdAndUserId(1L, 5L))
                .thenReturn(List.of(new InventoryItem(10L, 1L, 5L, sword(), 1)));

        ResponseEntity<?> response = inventoryService.getInventory(1L, 5L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void getInventoryDmIsAllowed() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(inventoryItemRepository.findByCampaignIdAndUserId(1L, 5L)).thenReturn(List.of());

        ResponseEntity<?> response = inventoryService.getInventory(1L, 5L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void getInventoryStrangerIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = inventoryService.getInventory(1L, 5L, 7L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getInventoryCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = inventoryService.getInventory(1L, 5L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- addItem ---

    @Test
    void addItemByDmIncrementsExistingHolding() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(sword()));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(new InventoryItem(10L, 1L, 5L, sword(), 2)));
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, 3);
        ResponseEntity<?> response = inventoryService.addItem(1L, 5L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InventoryItemDTO body = (InventoryItemDTO) response.getBody();
        assertThat(body.getQuantity()).isEqualTo(5);
    }

    @Test
    void addItemByDmCreatesNewHoldingWhenNoneExists() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(sword()));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.empty());
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, 3);
        ResponseEntity<?> response = inventoryService.addItem(1L, 5L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InventoryItemDTO body = (InventoryItemDTO) response.getBody();
        assertThat(body.getQuantity()).isEqualTo(3);
    }

    @Test
    void addItemBySelfIsAllowed() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(sword()));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.empty());
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, 3);
        ResponseEntity<?> response = inventoryService.addItem(1L, 5L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InventoryItemDTO body = (InventoryItemDTO) response.getBody();
        assertThat(body.getQuantity()).isEqualTo(3);
    }

    @Test
    void addItemByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, 3);
        ResponseEntity<?> response = inventoryService.addItem(1L, 5L, 7L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void addItemToPartyTargetIsBadRequest() {
        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, 3);
        ResponseEntity<?> response = inventoryService.addItem(1L, InventoryItem.PARTY_USER_ID, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addItemMissingQuantityIsBadRequest() {
        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, null);
        ResponseEntity<?> response = inventoryService.addItem(1L, 5L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // --- removeItem ---

    @Test
    void removeItemByDmDecrementsHolding() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(new InventoryItem(10L, 1L, 5L, sword(), 5)));
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        RemoveInventoryItemRequestDTO request = new RemoveInventoryItemRequestDTO(1L, 2);
        ResponseEntity<?> response = inventoryService.removeItem(1L, 5L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InventoryItemDTO body = (InventoryItemDTO) response.getBody();
        assertThat(body.getQuantity()).isEqualTo(3);
    }

    @Test
    void removeItemByDmDeletesHoldingWhenFullyRemoved() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        InventoryItem holding = new InventoryItem(10L, 1L, 5L, sword(), 2);
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(holding));

        RemoveInventoryItemRequestDTO request = new RemoveInventoryItemRequestDTO(1L, 2);
        ResponseEntity<?> response = inventoryService.removeItem(1L, 5L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void removeItemInsufficientQuantityIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(new InventoryItem(10L, 1L, 5L, sword(), 1)));

        RemoveInventoryItemRequestDTO request = new RemoveInventoryItemRequestDTO(1L, 2);
        ResponseEntity<?> response = inventoryService.removeItem(1L, 5L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void removeItemByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        RemoveInventoryItemRequestDTO request = new RemoveInventoryItemRequestDTO(1L, 1);
        ResponseEntity<?> response = inventoryService.removeItem(1L, 5L, 7L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // --- moveToParty ---

    @Test
    void moveToPartyDecrementsSourceAndCreatesPartyHolding() {
        InventoryItem source = new InventoryItem(10L, 1L, 5L, sword(), 5);
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(source));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, InventoryItem.PARTY_USER_ID, 1L))
                .thenReturn(Optional.empty());
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        MoveToPartyRequestDTO request = new MoveToPartyRequestDTO(2);
        ResponseEntity<?> response = inventoryService.moveToParty(1L, 5L, 5L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InventoryItemDTO body = (InventoryItemDTO) response.getBody();
        assertThat(body.getUserId()).isEqualTo(InventoryItem.PARTY_USER_ID);
        assertThat(body.getQuantity()).isEqualTo(2);
    }

    @Test
    void moveToPartyAddsToExistingPartyHolding() {
        InventoryItem source = new InventoryItem(10L, 1L, 5L, sword(), 5);
        InventoryItem existingParty = new InventoryItem(11L, 1L, InventoryItem.PARTY_USER_ID, sword(), 3);
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(source));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, InventoryItem.PARTY_USER_ID, 1L))
                .thenReturn(Optional.of(existingParty));
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        MoveToPartyRequestDTO request = new MoveToPartyRequestDTO(2);
        ResponseEntity<?> response = inventoryService.moveToParty(1L, 5L, 5L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InventoryItemDTO body = (InventoryItemDTO) response.getBody();
        assertThat(body.getQuantity()).isEqualTo(5);
    }

    @Test
    void moveToPartyDeletesSourceWhenFullyMoved() {
        InventoryItem source = new InventoryItem(10L, 1L, 5L, sword(), 2);
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(source));
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, InventoryItem.PARTY_USER_ID, 1L))
                .thenReturn(Optional.empty());
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));

        MoveToPartyRequestDTO request = new MoveToPartyRequestDTO(2);
        inventoryService.moveToParty(1L, 5L, 5L, 1L, request);

        org.mockito.Mockito.verify(inventoryItemRepository).delete(source);
    }

    @Test
    void moveToPartyInsufficientQuantityIsConflict() {
        InventoryItem source = new InventoryItem(10L, 1L, 5L, sword(), 1);
        when(inventoryItemRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 5L, 1L))
                .thenReturn(Optional.of(source));

        MoveToPartyRequestDTO request = new MoveToPartyRequestDTO(2);
        ResponseEntity<?> response = inventoryService.moveToParty(1L, 5L, 5L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void moveToPartyNonSelfIsForbidden() {
        MoveToPartyRequestDTO request = new MoveToPartyRequestDTO(1);
        ResponseEntity<?> response = inventoryService.moveToParty(1L, 5L, 7L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void moveToPartyFromPartyTargetIsBadRequest() {
        MoveToPartyRequestDTO request = new MoveToPartyRequestDTO(1);
        ResponseEntity<?> response = inventoryService.moveToParty(1L, InventoryItem.PARTY_USER_ID, InventoryItem.PARTY_USER_ID, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}

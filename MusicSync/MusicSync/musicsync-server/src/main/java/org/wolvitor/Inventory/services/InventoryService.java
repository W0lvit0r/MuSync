package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO;
import org.wolvitor.dtos.Inventory.RemoveInventoryItemRequestDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;
    private final CatalogItemRepository catalogItemRepository;
    private final CampaignRepository campaignRepository;

    public ResponseEntity<?> getInventory(Long campaignId, Long targetUserId, Long requesterUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        boolean isParty = InventoryItem.PARTY_USER_ID.equals(targetUserId);
        if (!isParty) {
            boolean isSelf = requesterUserId.equals(targetUserId);
            boolean isDm = CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId);
            if (!isSelf && !isDm) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("message", "only the campaign's DM or the player themselves can view this inventory"));
            }
        }

        List<InventoryItemDTO> items = inventoryItemRepository.findByCampaignIdAndUserId(campaignId, targetUserId)
                .stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(items);
    }

    public ResponseEntity<?> addItem(Long campaignId, Long targetUserId, Long requesterUserId, AddInventoryItemRequestDTO request) {
        if (InventoryItem.PARTY_USER_ID.equals(targetUserId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "cannot add items directly to the party inventory"));
        }
        if (request.getCatalogItemId() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "catalogItemId is required"));
        }
        if (request.getQuantity() == null || request.getQuantity() < 1) {
            return ResponseEntity.badRequest().body(Map.of("message", "quantity must be at least 1"));
        }

        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        boolean isSelf = requesterUserId.equals(targetUserId);
        boolean isDm = CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId);
        if (!isSelf && !isDm) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM or the player themselves can add items to this inventory"));
        }

        Optional<CatalogItem> catalogItemOptional = catalogItemRepository.findById(request.getCatalogItemId());
        if (catalogItemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        InventoryItem item = inventoryItemRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, targetUserId, request.getCatalogItemId())
                .orElseGet(() -> new InventoryItem(null, campaignId, targetUserId, catalogItemOptional.get(), 0));
        item.setQuantity(item.getQuantity() + request.getQuantity());
        InventoryItem saved = inventoryItemRepository.save(item);

        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> removeItem(Long campaignId, Long targetUserId, Long requesterUserId, RemoveInventoryItemRequestDTO request) {
        if (InventoryItem.PARTY_USER_ID.equals(targetUserId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "cannot remove items directly from the party inventory"));
        }
        if (request.getCatalogItemId() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "catalogItemId is required"));
        }
        if (request.getQuantity() == null || request.getQuantity() < 1) {
            return ResponseEntity.badRequest().body(Map.of("message", "quantity must be at least 1"));
        }

        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can remove items from a player's inventory"));
        }

        Optional<InventoryItem> holdingOptional = inventoryItemRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, targetUserId, request.getCatalogItemId());
        if (holdingOptional.isEmpty() || holdingOptional.get().getQuantity() < request.getQuantity()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "insufficient quantity held"));
        }

        InventoryItem holding = holdingOptional.get();
        int remaining = holding.getQuantity() - request.getQuantity();
        if (remaining == 0) {
            inventoryItemRepository.delete(holding);
            return ResponseEntity.ok().build();
        }
        holding.setQuantity(remaining);
        InventoryItem saved = inventoryItemRepository.save(holding);
        return ResponseEntity.ok(toDto(saved));
    }

    @Transactional
    public ResponseEntity<?> moveToParty(Long campaignId, Long targetUserId, Long requesterUserId, Long catalogItemId, MoveToPartyRequestDTO request) {
        if (InventoryItem.PARTY_USER_ID.equals(targetUserId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "cannot move an item from the party inventory into itself"));
        }
        if (!requesterUserId.equals(targetUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "players can only move items out of their own inventory"));
        }
        if (request.getQuantity() == null || request.getQuantity() < 1) {
            return ResponseEntity.badRequest().body(Map.of("message", "quantity must be at least 1"));
        }

        Optional<InventoryItem> sourceOptional = inventoryItemRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, targetUserId, catalogItemId);
        if (sourceOptional.isEmpty() || sourceOptional.get().getQuantity() < request.getQuantity()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "insufficient quantity held"));
        }
        InventoryItem source = sourceOptional.get();
        CatalogItem catalogItem = source.getCatalogItem();

        int remaining = source.getQuantity() - request.getQuantity();
        if (remaining == 0) {
            inventoryItemRepository.delete(source);
        } else {
            source.setQuantity(remaining);
            inventoryItemRepository.save(source);
        }

        InventoryItem partyHolding = inventoryItemRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, InventoryItem.PARTY_USER_ID, catalogItem.getId())
                .orElseGet(() -> new InventoryItem(null, campaignId, InventoryItem.PARTY_USER_ID, catalogItem, 0));
        partyHolding.setQuantity(partyHolding.getQuantity() + request.getQuantity());
        InventoryItem savedPartyHolding = inventoryItemRepository.save(partyHolding);

        return ResponseEntity.ok(toDto(savedPartyHolding));
    }

    private InventoryItemDTO toDto(InventoryItem entity) {
        InventoryItemDTO dto = new InventoryItemDTO();
        dto.setId(entity.getId());
        dto.setCampaignId(entity.getCampaignId());
        dto.setUserId(entity.getUserId());
        dto.setCatalogItem(CatalogItemMapper.toDto(entity.getCatalogItem()));
        dto.setQuantity(entity.getQuantity());
        return dto;
    }
}

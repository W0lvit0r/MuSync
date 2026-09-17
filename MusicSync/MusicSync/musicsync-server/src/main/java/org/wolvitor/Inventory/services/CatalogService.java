package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.Inventory.CreateCatalogItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CatalogService {

    private final CatalogItemRepository catalogItemRepository;
    private final CampaignRepository campaignRepository;

    public List<CatalogItemDTO> listCatalog(Long campaignId, ItemCategory category, ItemType itemType) {
        return catalogItemRepository.findVisibleToCampaign(campaignId, category, itemType)
                .stream()
                .map(CatalogItemMapper::toDto)
                .toList();
    }

    public ResponseEntity<?> createCatalogItem(Long campaignId, Long userId, CreateCatalogItemRequestDTO request) {
        if (request.getName() == null || request.getName().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "name is required"));
        }
        if (request.getItemType() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "itemType is required"));
        }

        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can create catalog items"));
        }

        Rarity rarity = request.getRarity() == null ? Rarity.UNKNOWN : request.getRarity();
        CatalogItem entity = new CatalogItem(
                null, request.getName(), request.getDescription(), request.getItemType(), rarity, request.getWeight());
        entity.setCampaignId(campaignId);
        CatalogItem saved = catalogItemRepository.save(entity);

        return ResponseEntity.ok(CatalogItemMapper.toDto(saved));
    }
}

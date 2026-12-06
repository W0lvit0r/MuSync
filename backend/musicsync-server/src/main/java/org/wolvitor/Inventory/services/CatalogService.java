package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.PotionCraft.repos.RecipeIngredientRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

// Catalog items (MUSYNC-190): everyone reads global items plus their own
// campaign's; only the campaign's DM writes, and only campaign items --
// global (seeded) items are read-only.
@Service
@RequiredArgsConstructor
public class CatalogService {

    private final CatalogItemRepository catalogItemRepository;
    private final CampaignRepository campaignRepository;
    private final BaseArmorRepository baseArmorRepository;
    private final BaseWeaponRepository baseWeaponRepository;
    // Read-only cross-module lookups: whether an item is still referenced
    // (delete) or held (attunability change).
    private final InventoryItemRepository inventoryItemRepository;
    private final PlayerIngredientHoldingRepository playerIngredientHoldingRepository;
    private final RecipeRepository recipeRepository;
    private final RecipeIngredientRepository recipeIngredientRepository;
    private final BackgroundRepository backgroundRepository;
    private final WeaponAttackActionSync weaponAttackActionSync;

    public List<CatalogItemDTO> listCatalog(Long campaignId, ItemCategory category, ItemType itemType) {
        return catalogItemRepository.findVisibleToCampaign(campaignId, category, itemType)
                .stream()
                .map(CatalogItemMapper::toDto)
                .toList();
    }

    public ResponseEntity<?> getCatalogItem(Long campaignId, Long userId, Long itemId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaignOptional.get(), userId)) {
            return forbidden("only members of this campaign can view its items");
        }
        return findVisible(campaignId, itemId)
                .<ResponseEntity<?>>map(item -> ResponseEntity.ok(CatalogItemMapper.toDto(item)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    public ResponseEntity<?> createCatalogItem(Long campaignId, Long userId, CatalogItemRequestDTO request) {
        ResponseEntity<?> accessError = checkDm(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        String shapeError = CatalogItemValidator.validateRequestShape(request.getCategory(), request);
        if (shapeError != null) {
            return badRequest(shapeError);
        }

        CatalogItem item = new CatalogItem();
        item.setCategory(request.getCategory());
        item.setCampaignId(campaignId);
        if (request.getCategory() == ItemCategory.ARMOR) {
            Long baseId = request.getArmor() == null ? null : request.getArmor().getBaseArmorId();
            if (baseId == null) {
                return badRequest("baseArmorId is required for ARMOR items");
            }
            Optional<BaseArmor> base = baseArmorRepository.findById(baseId);
            if (base.isEmpty()) {
                return badRequest("baseArmorId does not exist");
            }
            item.setWeight(base.get().getWeight());
            item.setValue(base.get().getValue());
            ItemArmorStats stats = CatalogItemMerger.armorStatsFrom(base.get());
            CatalogItemMerger.applyArmor(stats, request.getArmor());
            item.setArmorStats(stats);
        } else if (request.getCategory() == ItemCategory.WEAPON) {
            Long baseId = request.getWeapon() == null ? null : request.getWeapon().getBaseWeaponId();
            if (baseId == null) {
                return badRequest("baseWeaponId is required for WEAPON items");
            }
            Optional<BaseWeapon> base = baseWeaponRepository.findById(baseId);
            if (base.isEmpty()) {
                return badRequest("baseWeaponId does not exist");
            }
            item.setWeight(base.get().getWeight());
            item.setValue(base.get().getValue());
            ItemWeaponStats stats = CatalogItemMerger.weaponStatsFrom(base.get());
            CatalogItemMerger.applyWeapon(stats, request.getWeapon());
            item.setWeaponStats(stats);
        }
        CatalogItemMerger.applyTopLevel(item, request);

        String error = CatalogItemValidator.validate(item);
        if (error != null) {
            return badRequest(error);
        }
        weaponAttackActionSync.sync(item);
        CatalogItem saved = catalogItemRepository.save(item);
        return ResponseEntity.status(HttpStatus.CREATED).body(CatalogItemMapper.toDto(saved));
    }

    // Transactional: the item is a managed entity, so every change below is
    // flushed on commit -- a rejected merge must roll back (discardChanges).
    @Transactional
    public ResponseEntity<?> updateCatalogItem(Long campaignId, Long userId, Long itemId, CatalogItemRequestDTO request) {
        ResponseEntity<?> accessError = checkDm(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        Optional<CatalogItem> itemOptional = findVisible(campaignId, itemId);
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CatalogItem item = itemOptional.get();
        if (item.getCampaignId() == null) {
            return forbidden("global items can't be changed");
        }
        if (request.getCategory() != null && request.getCategory() != item.getCategory()) {
            return badRequest("category can't be changed after an item was created");
        }
        String shapeError = CatalogItemValidator.validateRequestShape(item.getCategory(), request);
        if (shapeError != null) {
            return badRequest(shapeError);
        }
        boolean attunabilityChanges = request.getAttunable() != null && request.getAttunable() != item.isAttunable();
        if (attunabilityChanges && inventoryItemRepository.existsByCatalogItem_Id(itemId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    "isAttunable can't change while the item is in an inventory; remove it from every inventory first"));
        }
        boolean switchesAttunabilityOff = attunabilityChanges && !request.getAttunable();
        boolean hasAttunementOnlyAbilities = item.getActions().stream().anyMatch(Action::isRequiresAttunement)
                || item.getPassives().stream().anyMatch(Passive::isRequiresAttunement);
        if (switchesAttunabilityOff && hasAttunementOnlyAbilities) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    "isAttunable can't be switched off while the item has attunement-only actions or passives"));
        }

        BaseArmor newArmorBase = null;
        if (request.getArmor() != null && request.getArmor().getBaseArmorId() != null) {
            Optional<BaseArmor> base = baseArmorRepository.findById(request.getArmor().getBaseArmorId());
            if (base.isEmpty()) {
                return badRequest("baseArmorId does not exist");
            }
            newArmorBase = base.get();
        }
        BaseWeapon newWeaponBase = null;
        if (request.getWeapon() != null && request.getWeapon().getBaseWeaponId() != null) {
            Optional<BaseWeapon> base = baseWeaponRepository.findById(request.getWeapon().getBaseWeaponId());
            if (base.isEmpty()) {
                return badRequest("baseWeaponId does not exist");
            }
            newWeaponBase = base.get();
        }

        // From here on the managed entity changes. Swapping the base only
        // swaps the reference; the values stay unless the request sends them.
        if (item.getCategory() == ItemCategory.ARMOR) {
            if (newArmorBase != null) {
                item.getArmorStats().setBaseArmor(newArmorBase);
            }
            CatalogItemMerger.applyArmor(item.getArmorStats(), request.getArmor());
        } else if (item.getCategory() == ItemCategory.WEAPON) {
            if (newWeaponBase != null) {
                item.getWeaponStats().setBaseWeapon(newWeaponBase);
            }
            CatalogItemMerger.applyWeapon(item.getWeaponStats(), request.getWeapon());
        }
        CatalogItemMerger.applyTopLevel(item, request);

        String error = CatalogItemValidator.validate(item);
        if (error != null) {
            discardChanges();
            return badRequest(error);
        }
        weaponAttackActionSync.sync(item);
        return ResponseEntity.ok(CatalogItemMapper.toDto(catalogItemRepository.save(item)));
    }

    public ResponseEntity<?> deleteCatalogItem(Long campaignId, Long userId, Long itemId) {
        ResponseEntity<?> accessError = checkDm(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        Optional<CatalogItem> itemOptional = findVisible(campaignId, itemId);
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CatalogItem item = itemOptional.get();
        if (item.getCampaignId() == null) {
            return forbidden("global items can't be deleted");
        }
        // No silent cascade into players' inventories or PotionCraft recipes.
        if (inventoryItemRepository.existsByCatalogItem_Id(itemId)
                || playerIngredientHoldingRepository.existsByCatalogItem_Id(itemId)
                || recipeRepository.existsByItemResult_Id(itemId)
                || recipeIngredientRepository.existsByCatalogItem_Id(itemId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    "this item is still used by an inventory, an ingredient holding or a recipe; remove it there first"));
        }
        // background_equipment_items restricts the delete at the database; answer 409 instead of a 500.
        if (backgroundRepository.existsByEquipment_Items_Id(itemId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    "this item is used by a background's starting equipment; remove it there first"));
        }
        catalogItemRepository.delete(item);
        return ResponseEntity.ok().build();
    }

    private ResponseEntity<?> checkDm(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can manage catalog items");
        }
        return null;
    }

    // Global items and this campaign's items; another campaign's items look
    // like they don't exist.
    private Optional<CatalogItem> findVisible(Long campaignId, Long itemId) {
        return catalogItemRepository.findById(itemId)
                .filter(item -> item.getCampaignId() == null || item.getCampaignId().equals(campaignId));
    }

    // Outside a transaction (plain unit tests) there is nothing to roll back.
    private static void discardChanges() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    private static ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private static ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}

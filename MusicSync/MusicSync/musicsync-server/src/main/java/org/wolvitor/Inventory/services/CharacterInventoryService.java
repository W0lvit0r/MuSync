package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.AttunementRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryCharacterDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.dtos.Inventory.InventoryQuantityRequestDTO;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// Character inventories and the Party Inventory (MUSYNC-193). Permissions
// map today's user rules onto characters: view/add = owner or DM,
// remove = DM, move to party = owner, party inventory = any member.
@Service
@RequiredArgsConstructor
public class CharacterInventoryService {

    static final int MAX_ATTUNED_ITEMS = 3;
    static final int MAX_COPIES_PER_REQUEST = 20;

    private final InventoryItemRepository inventoryItemRepository;
    private final CatalogItemRepository catalogItemRepository;
    private final CampaignRepository campaignRepository;
    private final CharacterRepository characterRepository;
    private final UserRepository userRepository;

    public record CharacterAccess(Campaign campaign, Character character) {
        public boolean isOwner(Long userId) {
            return userId.equals(character.getOwnerId());
        }

        public boolean isDm(Long userId) {
            return CampaignAuthUtils.isDungeonMaster(campaign, userId);
        }
    }

    public ResponseEntity<?> listInventoryCharacters(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Campaign campaign = campaignOptional.get();
        if (!CampaignAuthUtils.isMember(campaign, userId)) {
            return forbidden("only members of this campaign can view its inventories");
        }
        List<Character> characters = CampaignAuthUtils.isDungeonMaster(campaign, userId)
                ? characterRepository.findByCampaignIdOrderByIdAsc(campaignId)
                : characterRepository.findByCampaignIdAndOwnerIdOrderByIdAsc(campaignId, userId);
        List<Long> ownerIds = characters.stream().map(Character::getOwnerId).distinct().toList();
        // Not Collectors.toMap: it throws on a null value, and a user's name
        // is nullable (UserService.saveUser copies it unvalidated).
        Map<Long, String> ownerNames = new HashMap<>();
        userRepository.findAllById(ownerIds).forEach(user -> ownerNames.put(user.getId(), user.getName()));
        return ResponseEntity.ok(characters.stream()
                .map(c -> new InventoryCharacterDTO(c.getId(), c.getName(), c.getOwnerId(), ownerNames.get(c.getOwnerId())))
                .toList());
    }

    public ResponseEntity<?> getCharacterInventory(Long campaignId, Long userId, Long characterId) {
        Object accessOrError = findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden("only the character's owner or the campaign's DM can view this inventory");
        }
        return ResponseEntity.ok(inventoryOf(characterId));
    }

    @Transactional
    public ResponseEntity<?> addItem(Long campaignId, Long userId, Long characterId, AddInventoryItemRequestDTO request) {
        Object accessOrError = findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden("only the character's owner or the campaign's DM can add items to this inventory");
        }
        if (request.getCatalogItemId() == null) {
            return badRequest("catalogItemId is required");
        }
        ResponseEntity<?> quantityError = checkQuantity(request.getQuantity());
        if (quantityError != null) {
            return quantityError;
        }
        Optional<CatalogItem> itemOptional = catalogItemRepository.findById(request.getCatalogItemId())
                .filter(item -> item.getCampaignId() == null || item.getCampaignId().equals(campaignId));
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CatalogItem item = itemOptional.get();
        Character character = access.character();

        if (item.isAttunable()) {
            // Attunable items don't stack: every copy is its own entry, so
            // each one can be attuned on its own.
            if (request.getQuantity() > MAX_COPIES_PER_REQUEST) {
                return badRequest("at most " + MAX_COPIES_PER_REQUEST + " copies of an attunable item can be added at once");
            }
            for (int i = 0; i < request.getQuantity(); i++) {
                inventoryItemRepository.save(newEntry(character, item, 1));
            }
        } else {
            InventoryItem stack = inventoryItemRepository
                    .findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(characterId, item.getId())
                    .orElseGet(() -> newEntry(character, item, 0));
            stack.setQuantity(stack.getQuantity() + request.getQuantity());
            inventoryItemRepository.save(stack);
        }
        return ResponseEntity.ok(inventoryOf(characterId));
    }

    @Transactional
    public ResponseEntity<?> removeItem(Long campaignId, Long userId, Long characterId, Long entryId,
                                        InventoryQuantityRequestDTO request) {
        Object accessOrError = findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        if (!((CharacterAccess) accessOrError).isDm(userId)) {
            return forbidden("only the campaign's DM can remove items from a character's inventory");
        }
        ResponseEntity<?> quantityError = checkQuantity(request.getQuantity());
        if (quantityError != null) {
            return quantityError;
        }
        Optional<InventoryItem> entryOptional = findEntry(characterId, entryId);
        if (entryOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        InventoryItem entry = entryOptional.get();
        if (entry.getQuantity() < request.getQuantity()) {
            return insufficientQuantity();
        }
        takeFrom(entry, request.getQuantity());
        return ResponseEntity.ok(inventoryOf(characterId));
    }

    @Transactional
    public ResponseEntity<?> moveToParty(Long campaignId, Long userId, Long characterId, Long entryId,
                                         InventoryQuantityRequestDTO request) {
        Object accessOrError = findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        if (!((CharacterAccess) accessOrError).isOwner(userId)) {
            return forbidden("only the character's owner can move items to the party inventory");
        }
        ResponseEntity<?> quantityError = checkQuantity(request.getQuantity());
        if (quantityError != null) {
            return quantityError;
        }
        Optional<InventoryItem> entryOptional = findEntry(characterId, entryId);
        if (entryOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        InventoryItem entry = entryOptional.get();
        if (entry.getQuantity() < request.getQuantity()) {
            return insufficientQuantity();
        }

        if (!entry.isStackable()) {
            // A single copy: the entry itself moves (and is no longer attuned).
            entry.setCharacterId(null);
            entry.setUserId(InventoryItem.PARTY_USER_ID);
            entry.setAttuned(false);
            entry.setFromBackground(false);
            inventoryItemRepository.save(entry);
        } else {
            takeFrom(entry, request.getQuantity());
            CatalogItem item = entry.getCatalogItem();
            InventoryItem partyStack = inventoryItemRepository
                    .findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                            campaignId, InventoryItem.PARTY_USER_ID, item.getId())
                    .orElseGet(() -> new InventoryItem(null, campaignId, InventoryItem.PARTY_USER_ID, item, 0));
            partyStack.setQuantity(partyStack.getQuantity() + request.getQuantity());
            inventoryItemRepository.save(partyStack);
        }
        return ResponseEntity.ok(inventoryOf(characterId));
    }

    // The character row is locked for the rest of the transaction (see
    // findCharacterForUpdate), so two parallel requests for the same
    // character can't both take the last slot.
    @Transactional
    public ResponseEntity<?> setAttunement(Long campaignId, Long userId, Long characterId, Long entryId,
                                           AttunementRequestDTO request) {
        Object accessOrError = findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden("only the character's owner or the campaign's DM can change attunement");
        }
        if (request.getAttuned() == null) {
            return badRequest("attuned is required");
        }
        Optional<InventoryItem> entryOptional = inventoryItemRepository.findById(entryId)
                .filter(entry -> campaignId.equals(entry.getCampaignId()));
        if (entryOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        InventoryItem entry = entryOptional.get();
        if (entry.getCharacterId() == null) {
            return badRequest("party inventory entries can't be attuned");
        }
        if (!characterId.equals(entry.getCharacterId())) {
            return ResponseEntity.notFound().build();
        }
        if (request.getAttuned() && !entry.isAttuned()) {
            if (!entry.getCatalogItem().isAttunable()) {
                return badRequest("this item can't be attuned");
            }
            if (inventoryItemRepository.countByCharacterIdAndAttunedTrue(characterId) >= MAX_ATTUNED_ITEMS) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("message", "A character can be attuned to at most " + MAX_ATTUNED_ITEMS + " items."));
            }
        }
        entry.setAttuned(request.getAttuned());
        inventoryItemRepository.save(entry);
        return ResponseEntity.ok(inventoryOf(characterId));
    }

    public ResponseEntity<?> getPartyInventory(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaignOptional.get(), userId)) {
            return forbidden("only members of this campaign can view the party inventory");
        }
        return ResponseEntity.ok(inventoryItemRepository
                .findByCampaignIdAndUserIdAndCharacterIdIsNullOrderByIdAsc(campaignId, InventoryItem.PARTY_USER_ID)
                .stream()
                .map(CharacterInventoryService::toDto)
                .toList());
    }

    // --- helpers ---

    // The campaign and the character, or the ResponseEntity to send
    // (404 unknown campaign, 404 unknown character or one of another campaign).
    public Object findCharacter(Long campaignId, Long characterId) {
        return findCharacter(campaignId, characterId, characterRepository::findById);
    }

    // Same, but the character row stays locked (SELECT ... FOR UPDATE) until
    // the transaction ends. Every inventory change takes this lock first, so
    // changes to one character's inventory run one after another: no lost
    // update between attunement and move/remove (entries have no @Version),
    // and no two parallel inserts of the same new stack. This relies on READ
    // COMMITTED (PostgreSQL's default): once a waiting request gets the lock,
    // its next queries see what the request before it committed. The Party
    // Inventory's stacks belong to the whole campaign and are not covered by
    // this lock (move-to-party vs. TeamUp brewing); that race is accepted.
    public Object findCharacterForUpdate(Long campaignId, Long characterId) {
        return findCharacter(campaignId, characterId, characterRepository::findByIdForUpdate);
    }

    Object findCharacter(Long campaignId, Long characterId, Function<Long, Optional<Character>> lookup) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Optional<Character> characterOptional = lookup.apply(characterId)
                .filter(character -> campaignId.equals(character.getCampaignId()));
        if (characterOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return new CharacterAccess(campaignOptional.get(), characterOptional.get());
    }

    Optional<InventoryItem> findEntry(Long characterId, Long entryId) {
        return inventoryItemRepository.findById(entryId)
                .filter(entry -> characterId.equals(entry.getCharacterId()));
    }

    List<InventoryItemDTO> inventoryOf(Long characterId) {
        return inventoryItemRepository.findByCharacterIdOrderByIdAsc(characterId).stream()
                .map(CharacterInventoryService::toDto)
                .toList();
    }

    private void takeFrom(InventoryItem entry, int quantity) {
        int remaining = entry.getQuantity() - quantity;
        if (remaining == 0) {
            inventoryItemRepository.delete(entry);
        } else {
            entry.setQuantity(remaining);
            inventoryItemRepository.save(entry);
        }
    }

    private static InventoryItem newEntry(Character character, CatalogItem item, int quantity) {
        return InventoryItem.forCharacter(character.getCampaignId(), character.getOwnerId(), character.getId(), item, quantity);
    }

    static InventoryItemDTO toDto(InventoryItem entity) {
        InventoryItemDTO dto = new InventoryItemDTO();
        dto.setId(entity.getId());
        dto.setCampaignId(entity.getCampaignId());
        dto.setUserId(entity.getUserId());
        dto.setCharacterId(entity.getCharacterId());
        dto.setCatalogItem(CatalogItemMapper.toDto(entity.getCatalogItem()));
        dto.setQuantity(entity.getQuantity());
        dto.setAttuned(entity.isAttuned());
        return dto;
    }

    private static ResponseEntity<?> checkQuantity(Integer quantity) {
        if (quantity == null || quantity < 1) {
            return badRequest("quantity must be at least 1");
        }
        return null;
    }

    private static ResponseEntity<?> insufficientQuantity() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "insufficient quantity held"));
    }

    public static ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    public static ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}

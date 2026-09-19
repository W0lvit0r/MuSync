package org.wolvitor.ConsentSheet.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.ConsentSheet.entities.ConsentItem;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.ConsentSheet.ConsentItemDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentItemRequestDTO;

import java.util.Map;
import java.util.Optional;

// Owns a campaign's ConsentItems: provisioning them on first access, and
// (from MUSYNC-245) the DM's list/add/rename/delete operations on them.
@Service
@RequiredArgsConstructor
@Slf4j
public class ConsentItemService {

    private static final int MAX_NAME_LENGTH = 120;

    private final ConsentItemRepository consentItemRepository;
    // consentSelectionRepository and campaignRepository are unused until the
    // DM CRUD methods land (MUSYNC-245): deleting an item has to delete the
    // answers for it, and every CRUD entry point is DM-gated on the campaign's
    // owner. They are declared here so the constructor stays stable across
    // both changes.
    private final ConsentSelectionRepository consentSelectionRepository;
    private final CampaignRepository campaignRepository;
    private final ConsentItemProvisioner provisioner;

    // Called by every entry point that touches a campaign's consent sheet.
    // Deliberately NOT @Transactional: the provisioner's transaction has to be
    // allowed to roll back on its own so the catch below is meaningful. If a
    // concurrent first access won the race, its items are committed and this
    // call has nothing left to do - the violation is the success signal.
    public void ensureProvisioned(Long campaignId) {
        if (consentItemRepository.existsByCampaignId(campaignId)) {
            return;
        }
        try {
            provisioner.provision(campaignId);
        } catch (DataIntegrityViolationException e) {
            log.debug("Consent items for campaign {} were provisioned concurrently.", campaignId);
        }
    }

    public ResponseEntity<?> listItems(Long campaignId, Long userId) {
        ResponseEntity<?> denied = requireDm(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        ensureProvisioned(campaignId);
        return ResponseEntity.ok(consentItemRepository.findByCampaignIdOrderByOrderingAsc(campaignId)
                .stream().map(this::toDto).toList());
    }

    public ResponseEntity<?> createItem(Long campaignId, Long userId, ConsentItemRequestDTO request) {
        ResponseEntity<?> denied = requireDm(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        ensureProvisioned(campaignId);

        String name = request == null || request.getName() == null ? "" : request.getName().trim();
        ResponseEntity<?> invalid = validateName(name);
        if (invalid != null) {
            return invalid;
        }
        if (consentItemRepository.findByCampaignIdAndNameIgnoreCase(campaignId, name).isPresent()) {
            return conflict();
        }

        int ordering = consentItemRepository.findFirstByCampaignIdOrderByOrderingDesc(campaignId)
                .map(item -> item.getOrdering() + 1)
                .orElse(1);
        ConsentItem created = consentItemRepository.save(new ConsentItem(
                null, campaignId, name, trimToNull(request.getDescription()), ordering, null));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(created));
    }

    public ResponseEntity<?> renameItem(Long campaignId, Long userId, Long itemId, ConsentItemRequestDTO request) {
        ResponseEntity<?> denied = requireDm(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        ensureProvisioned(campaignId);

        Optional<ConsentItem> itemOptional = consentItemRepository.findByIdAndCampaignId(itemId, campaignId);
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        String name = request == null || request.getName() == null ? "" : request.getName().trim();
        ResponseEntity<?> invalid = validateName(name);
        if (invalid != null) {
            return invalid;
        }
        // An item is allowed to keep its own name; only a *different* item
        // already holding it is a conflict.
        Optional<ConsentItem> clash = consentItemRepository.findByCampaignIdAndNameIgnoreCase(campaignId, name);
        if (clash.isPresent() && !clash.get().getId().equals(itemId)) {
            return conflict();
        }

        ConsentItem item = itemOptional.get();
        item.setName(name);
        item.setDescription(trimToNull(request.getDescription()));
        return ResponseEntity.ok(toDto(consentItemRepository.save(item)));
    }

    public ResponseEntity<?> deleteItem(Long campaignId, Long userId, Long itemId) {
        ResponseEntity<?> denied = requireDm(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        ensureProvisioned(campaignId);

        Optional<ConsentItem> itemOptional = consentItemRepository.findByIdAndCampaignId(itemId, campaignId);
        if (itemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // Hard delete, per MUSYNC-243: the item and every player's answer for
        // it go together. The FK's ON DELETE CASCADE backs this up, but doing
        // it explicitly keeps the intent visible and the JPA cache honest.
        consentSelectionRepository.deleteByItemId(itemId);
        consentItemRepository.delete(itemOptional.get());
        return ResponseEntity.noContent().build();
    }

    // Returns null when the caller may proceed, or the error response to send.
    private ResponseEntity<?> requireDm(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can edit the consent sheet"));
        }
        return null;
    }

    private ResponseEntity<?> validateName(String trimmedName) {
        if (trimmedName.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "name is required"));
        }
        if (trimmedName.length() > MAX_NAME_LENGTH) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "name must be at most " + MAX_NAME_LENGTH + " characters"));
        }
        return null;
    }

    private ResponseEntity<?> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "a topic with that name already exists in this campaign"));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ConsentItemDTO toDto(ConsentItem item) {
        return new ConsentItemDTO(item.getId(), item.getName(), item.getDescription(), item.getOrdering());
    }
}

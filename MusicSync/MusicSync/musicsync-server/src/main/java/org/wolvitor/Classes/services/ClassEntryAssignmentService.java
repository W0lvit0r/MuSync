package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ClassEntryAssignmentRequestDTO;
import org.wolvitor.dtos.Classes.ClassEntryDTO;
import org.wolvitor.dtos.Classes.ClassEntrySubclassRequestDTO;

import java.util.Map;
import java.util.Optional;

// DM-Space class-entry assignment (class-model-merge Task 5, D-DM-class-
// entry-assignment): lets the DM point one of a character's class entries
// (character_classes rows) at a class -- global or this campaign's own --
// without touching the character sheet page, which is the player's own
// view.
@Service
@RequiredArgsConstructor
public class ClassEntryAssignmentService {

    private final CampaignRepository campaignRepository;
    private final CharacterClassEntryRepository entryRepository;
    private final CharacterClassRepository classRepository;
    private final SubclassCatalog catalog;
    // D4: a class/subclass change moves an imported character's adjustment rows.
    private final ImportAdjustmentService importAdjustmentService;

    public ResponseEntity<?> list(Long campaignId, Long userId) {
        ResponseEntity<?> denied = dmOnly(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(entryRepository.findByCharacter_CampaignIdOrderByIdAsc(campaignId).stream()
                .map(ClassEntryAssignmentService::toDto).toList());
    }

    // @Transactional: not strictly needed for the single save below, but
    // matches every other mutating method on this class of service
    // (ClassManagementService) rather than being the one silent exception.
    @Transactional
    public ResponseEntity<?> assign(Long campaignId, Long userId, Long entryId, ClassEntryAssignmentRequestDTO request) {
        ResponseEntity<?> denied = dmOnly(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        Optional<Class> entry = entryInCampaign(campaignId, entryId);
        if (entry.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request == null || request.getClassId() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "classId is required"));
        }
        Optional<CharacterClass> target = classRepository.findById(request.getClassId())
                .filter(c -> c.isGlobal() || campaignId.equals(c.getCampaignId()));
        if (target.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message",
                    "classId must be a global class or a class of this campaign"));
        }
        // Sets linkedClass on the existing entry and saves that same
        // instance -- the entry keeps its id, so character_spells.
        // character_class_id and any prepared-caster counters keyed to this
        // entry stay attached rather than pointing at a row that no longer
        // exists.
        //
        // D12: a subclass belongs to one class, so moving the entry to a
        // different class drops the subclass link. The imported subclass
        // text (subclassName) stays -- it is what the PDF said (D16). The
        // same class again leaves the link alone.
        CharacterClass current = entry.get().getLinkedClass();
        if (current == null || !current.getId().equals(target.get().getId())) {
            entry.get().setLinkedSubclass(null);
        }
        entry.get().setLinkedClass(target.get());
        importAdjustmentService.retargetIfImported(entry.get().getCharacter());
        return ResponseEntity.ok(toDto(entryRepository.save(entry.get())));
    }

    // D12, A1: links (or, with a null subclassId, unlinks) a subclass from
    // the entry's class's effective set in this campaign.
    @Transactional
    public ResponseEntity<?> assignSubclass(Long campaignId, Long userId, Long entryId,
                                            ClassEntrySubclassRequestDTO request) {
        ResponseEntity<?> denied = dmOnly(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        Optional<Class> entry = entryInCampaign(campaignId, entryId);
        if (entry.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "body is required"));
        }
        if (request.getSubclassId() == null) {
            entry.get().setLinkedSubclass(null);
            importAdjustmentService.retargetIfImported(entry.get().getCharacter());
            return ResponseEntity.ok(toDto(entryRepository.save(entry.get())));
        }
        CharacterClass linked = entry.get().getLinkedClass();
        if (linked == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "assign a class to this entry first"));
        }
        Optional<Subclass> subclass = catalog.effectiveSet(linked, campaignId).stream()
                .map(SubclassCatalog.EffectiveSubclass::subclass)
                .filter(s -> request.getSubclassId().equals(s.getId()))
                .findFirst();
        if (subclass.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message",
                    "subclassId must be a subclass of " + linked.getName() + " in this campaign"));
        }
        entry.get().setLinkedSubclass(subclass.get());
        importAdjustmentService.retargetIfImported(entry.get().getCharacter());
        return ResponseEntity.ok(toDto(entryRepository.save(entry.get())));
    }

    // Reached through the owning character's campaign -- an entry belonging
    // to another campaign's character never matches, so this is a 404,
    // never a cross-campaign edit.
    private Optional<Class> entryInCampaign(Long campaignId, Long entryId) {
        return entryRepository.findById(entryId)
                .filter(e -> e.getCharacter() != null && campaignId.equals(e.getCharacter().getCampaignId()));
    }

    // Campaign 404, DM 403 -- same preamble as every ClassManagementService
    // method.
    private ResponseEntity<?> dmOnly(Long campaignId, Long userId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaign.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "only the campaign's DM can access DM-Space"));
        }
        return null;
    }

    static ClassEntryDTO toDto(Class entry) {
        CharacterClass linked = entry.getLinkedClass();
        Subclass subclass = entry.getLinkedSubclass();
        return new ClassEntryDTO(entry.getId(), entry.getCharacter().getId(), entry.getCharacter().getName(),
                entry.getName(), entry.getLevel(), linked == null ? null : linked.getId(), entry.displayName(),
                subclass == null ? null : subclass.getId(), entry.getSubclassName(),
                subclass == null ? null : subclass.getName());
    }
}

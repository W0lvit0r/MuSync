package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Species.SpeciesEntryDTO;
import org.wolvitor.dtos.Species.SpeciesEntryRequestDTO;

import java.util.Map;
import java.util.Optional;

// DM-Space species assignment (species D9-D11): points a character at a
// leaf species the campaign can see, or unlinks it.
@Service
@RequiredArgsConstructor
public class SpeciesEntryService {

    private final CampaignRepository campaignRepository;
    private final CharacterRepository characterRepository;
    private final SpeciesCatalog catalog;
    private final SpeciesLinker linker;
    // D4: a species change moves an imported character's adjustment rows.
    private final ImportAdjustmentService importAdjustmentService;

    public ResponseEntity<?> list(Long campaignId, Long userId) {
        ResponseEntity<?> denied = dmOnly(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(characterRepository.findByCampaignIdOrderByIdAsc(campaignId).stream()
                .map(SpeciesEntryService::toDto).toList());
    }

    @Transactional
    public ResponseEntity<?> assign(Long campaignId, Long userId, Long characterId, SpeciesEntryRequestDTO request) {
        ResponseEntity<?> denied = dmOnly(campaignId, userId);
        if (denied != null) {
            return denied;
        }
        Optional<Character> character = characterRepository.findById(characterId)
                .filter(c -> campaignId.equals(c.getCampaignId()));
        if (character.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "body is required"));
        }
        if (request.getSpeciesId() == null) {
            linker.link(character.get(), null);
            importAdjustmentService.retargetIfImported(character.get());
            return ResponseEntity.ok(toDto(characterRepository.save(character.get())));
        }
        Optional<Species> species = catalog.findVisible(campaignId, request.getSpeciesId());
        if (species.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message",
                    "speciesId must be a global species or a species of this campaign"));
        }
        if (!SpeciesCatalog.isLeaf(species.get())) {
            return ResponseEntity.badRequest().body(Map.of("message",
                    species.get().getName() + " is a parent species; link one of its subspecies"));
        }
        linker.link(character.get(), species.get());
        importAdjustmentService.retargetIfImported(character.get());
        return ResponseEntity.ok(toDto(characterRepository.save(character.get())));
    }

    private ResponseEntity<?> dmOnly(Long campaignId, Long userId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaign.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can access DM-Space"));
        }
        return null;
    }

    static SpeciesEntryDTO toDto(Character character) {
        Species linked = character.getLinkedSpecies();
        return new SpeciesEntryDTO(character.getId(), character.getName(), character.getSpecies(),
                linked == null ? null : linked.getId(), linked == null ? null : linked.getName(),
                character.getSpeciesSpellcastingAbility());
    }
}

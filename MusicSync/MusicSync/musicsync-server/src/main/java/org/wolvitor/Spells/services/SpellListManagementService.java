package org.wolvitor.Spells.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Spells.IdNameDTO;
import org.wolvitor.dtos.Spells.SpellListClassesRequestDTO;
import org.wolvitor.dtos.Spells.SpellListDTO;
import org.wolvitor.dtos.Spells.SpellListRequestDTO;
import org.wolvitor.dtos.Spells.SpellListSpellsRequestDTO;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SpellListManagementService {

    static final String OUTDATED_CLIENT_MESSAGE = "This app version is out of date. Update the app to edit spell-list classes.";

    private final SpellListRepository spellListRepository;
    private final CharacterClassRepository characterClassRepository;
    private final SpellRepository spellRepository;
    private final CampaignRepository campaignRepository;

    public ResponseEntity<?> listSpellLists(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access spell lists");
        }

        List<SpellListDTO> dtos = spellListRepository.findByCampaignId(campaignId).stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    public ResponseEntity<?> getSpellList(Long campaignId, Long userId, Long listId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access spell lists");
        }

        Optional<SpellList> listOptional = findInCampaign(campaignId, listId);
        if (listOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(listOptional.get()));
    }

    public ResponseEntity<?> createSpellList(Long campaignId, Long userId, SpellListRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can create spell lists");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (spellListRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a spell list named '" + request.getName() + "' already exists in this campaign"));
        }

        SpellList entity = new SpellList(null, campaignId, request.getName(), new ArrayList<>(), new ArrayList<>());
        SpellList saved = spellListRepository.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    public ResponseEntity<?> renameSpellList(Long campaignId, Long userId, Long listId, SpellListRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can rename spell lists");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }

        Optional<SpellList> listOptional = findInCampaign(campaignId, listId);
        if (listOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SpellList entity = listOptional.get();
        if (!entity.getName().equalsIgnoreCase(request.getName())
                && spellListRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a spell list named '" + request.getName() + "' already exists in this campaign"));
        }

        entity.setName(request.getName());
        SpellList saved = spellListRepository.save(entity);
        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> deleteSpellList(Long campaignId, Long userId, Long listId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can delete spell lists");
        }

        Optional<SpellList> listOptional = findInCampaign(campaignId, listId);
        if (listOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        spellListRepository.delete(listOptional.get());
        return ResponseEntity.ok().build();
    }

    public ResponseEntity<?> setClasses(Long campaignId, Long userId, Long listId, SpellListClassesRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit spell lists");
        }
        Optional<SpellList> listOptional = findInCampaign(campaignId, listId);
        if (listOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        SpellList entity = listOptional.get();
        // D10: the pre-merge shape must never be read as "no classes" --
        // that would wipe the list for anyone on an old app version.
        if (request.getGlobalClassIds() != null || request.getHomebrewClassIds() != null) {
            return badRequest(OUTDATED_CLIENT_MESSAGE);
        }
        if (request.getClassIds() == null) {
            return badRequest("classIds is required");
        }
        List<Long> classIds = request.getClassIds();
        // findAllById throws InvalidDataAccessApiUsageException (a 500) on a
        // null element, so a body like {"classIds": [3, null]} gets a clean
        // 400 here instead.
        if (containsNull(classIds)) {
            return badRequest("one or more ids are null");
        }
        List<CharacterClass> classes = characterClassRepository.findAllById(classIds);
        boolean allUsable = classes.stream().allMatch(c -> c.isGlobal() || campaignId.equals(c.getCampaignId()));
        if (classes.size() != new HashSet<>(classIds).size() || !allUsable) {
            return badRequest("one or more class ids are neither global classes nor classes of this campaign");
        }
        entity.setClasses(new ArrayList<>(classes));
        SpellList saved = spellListRepository.save(entity);
        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> setSpells(Long campaignId, Long userId, Long listId, SpellListSpellsRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit spell lists");
        }
        Optional<SpellList> listOptional = findInCampaign(campaignId, listId);
        if (listOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<Long> spellIds = request.getSpellIds() == null ? List.of() : request.getSpellIds();
        if (containsNull(spellIds)) {
            return badRequest("one or more ids are null");
        }
        List<Spell> spells = spellRepository.findAllById(spellIds);
        boolean allAccessible = spells.stream()
                .allMatch(spell -> spell.getCampaignId() == null || campaignId.equals(spell.getCampaignId()));
        if (spells.size() != new HashSet<>(spellIds).size() || !allAccessible) {
            return badRequest("one or more spell ids do not exist or are not accessible in this campaign");
        }

        SpellList entity = listOptional.get();
        entity.setSpells(spells);
        SpellList saved = spellListRepository.save(entity);
        return ResponseEntity.ok(toDto(saved));
    }

    private static boolean containsNull(List<Long> ids) {
        return ids.stream().anyMatch(Objects::isNull);
    }

    private Optional<SpellList> findInCampaign(Long campaignId, Long listId) {
        return spellListRepository.findById(listId)
                .filter(list -> campaignId.equals(list.getCampaignId()));
    }

    SpellListDTO toDto(SpellList entity) {
        // Null-guarded for consistency with ClassManagementService.toDto,
        // even though creation always initializes empty ArrayLists.
        List<IdNameDTO> classes = entity.getClasses() == null ? List.of() : entity.getClasses().stream()
                .map(cc -> new IdNameDTO(cc.getId(), cc.getName()))
                .toList();
        List<IdNameDTO> spells = entity.getSpells() == null ? List.of() : entity.getSpells().stream()
                .map(spell -> new IdNameDTO(spell.getId(), spell.getName()))
                .toList();
        return new SpellListDTO(entity.getId(), entity.getCampaignId(), entity.getName(), classes, spells);
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}

package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Inventory.services.CharacterInventoryService.CharacterAccess;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellRequestDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A character's own spell rows. Readable and writable by the character's
// owner OR the campaign's DM (spells-views D1) -- the same rule, and the same
// CharacterAccess check, as CharacterConditionService. "DM" means the
// campaign's owner (CampaignAuthUtils.isDungeonMaster): a co-owner is NOT a
// DM here, and neither is an ordinary campaign member. Never widen this to
// CampaignAuthUtils.isMember -- that would let every player edit every other
// player's spells.
//
// Every route that changes a row records who changed it and when
// (CharacterSpell.lastModifiedBy/At), because a player's prepared list can
// now change without the player acting. SpellbookAssembler surfaces that
// trail on the sheet whenever the last editor was not the character's owner.
@Service
@RequiredArgsConstructor
public class CharacterSpellService {

    static final String FORBIDDEN_VIEW =
            "only the character's owner or the campaign's DM can view this character's spells";
    static final String FORBIDDEN_CHANGE =
            "only the character's owner or the campaign's DM can change this character's spells";
    static final String AMBIGUOUS_SPELL_ROW =
            "this spell is held through more than one class; say which with classId";

    private final CharacterInventoryService characterInventoryService;
    private final SpellRepository spellRepository;
    private final CharacterSpellRepository characterSpellRepository;

    public ResponseEntity<?> listCharacterSpells(Long campaignId, Long characterId, Long userId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_VIEW);
        }

        List<CharacterSpellDTO> dtos = characterSpellRepository.findByCharacter_Id(characterId).stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    // The write routes take the character row lock (findCharacterForUpdate),
    // as CharacterConditionService.setCondition does: now that two people
    // can edit one spellbook, the owner's and the DM's writes to the same
    // character run one after another rather than interleaving.
    @Transactional
    public ResponseEntity<?> addCharacterSpell(Long campaignId, Long characterId, Long userId, CharacterSpellRequestDTO request) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_CHANGE);
        }
        Character character = access.character();
        if (request.getSpellId() == null || request.getKnown() == null || request.getPrepared() == null) {
            return badRequest("spellId, known, and prepared are required");
        }

        Optional<Spell> spellOptional = spellRepository.findById(request.getSpellId())
                .filter(spell -> spell.getCampaignId() == null || campaignId.equals(spell.getCampaignId()));
        if (spellOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (characterSpellRepository.existsByCharacter_IdAndSpell_Id(characterId, request.getSpellId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this character already has that spell"));
        }

        CharacterSpell row = new CharacterSpell(null, character, spellOptional.get(),
                request.getPrepared(), request.getKnown());
        recordChange(row, userId);
        CharacterSpell saved = characterSpellRepository.save(row);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    @Transactional
    public ResponseEntity<?> updateCharacterSpell(Long campaignId, Long characterId, Long spellId, Long userId,
                                                   CharacterSpellUpdateRequestDTO request) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_CHANGE);
        }

        // The guard above must run before this: it's a spell-row lookup, and
        // a stranger has to get 403, never a 400 that reveals the character
        // holds this spell through more than one class.
        Object rowOrError = resolveRowForPatch(characterId, spellId, request.getClassId());
        if (rowOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterSpell existing = (CharacterSpell) rowOrError;
        boolean changed = false;
        if (request.getKnown() != null && request.getKnown() != existing.isKnown()) {
            existing.setKnown(request.getKnown());
            changed = true;
        }
        if (request.getPrepared() != null && request.getPrepared() != existing.isPrepared()) {
            existing.setPrepared(request.getPrepared());
            changed = true;
        }
        // Only a real change moves the trail: a PATCH that restates the
        // current values must not claim someone "changed" the row.
        if (changed) {
            recordChange(existing, userId);
        }
        CharacterSpell saved = characterSpellRepository.save(existing);
        return ResponseEntity.ok(toDto(saved));
    }

    // Idempotent upsert behind PUT .../spells/{spellId}: creates the row
    // (known=true, prepared=true) when this character has never prepared
    // this spell through this class, or just flips prepared=true when it
    // has -- so the frontend never has to know which case it's in. A
    // second class entry for the same spell is a second row, not a
    // conflict: see CharacterSpell's widened unique constraint.
    @Transactional
    public ResponseEntity<?> prepareCharacterSpell(Long campaignId, Long characterId, Long spellId, Long userId,
                                                    Long classId) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_CHANGE);
        }
        Character character = access.character();

        Optional<Class> classEntry = character.getClasses().stream()
                .filter(entry -> entry.getId().equals(classId))
                .findFirst();
        if (classEntry.isEmpty()) {
            return badRequest("classId must be one of this character's class entries");
        }

        Optional<Spell> spellOptional = spellRepository.findById(spellId)
                .filter(spell -> spell.getCampaignId() == null || campaignId.equals(spell.getCampaignId()));
        if (spellOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Optional<CharacterSpell> existingOptional = characterSpellRepository
                .findByCharacter_IdAndSpell_IdAndCharacterClass_Id(characterId, spellId, classId);
        CharacterSpell toSave;
        HttpStatus status;
        if (existingOptional.isPresent()) {
            toSave = existingOptional.get();
            // Idempotent: re-preparing a prepared row changes nothing, so it
            // leaves the trail where it was.
            if (!toSave.isPrepared()) {
                toSave.setPrepared(true);
                recordChange(toSave, userId);
            }
            status = HttpStatus.OK;
        } else {
            toSave = new CharacterSpell(null, character, spellOptional.get(), true, true);
            toSave.setCharacterClass(classEntry.get());
            recordChange(toSave, userId);
            status = HttpStatus.CREATED;
        }
        CharacterSpell saved = characterSpellRepository.save(toSave);
        return ResponseEntity.status(status).body(toDto(saved));
    }

    // No trail is written here: the trail lives ON the row, and this route
    // deletes the row. Recording who removed a spell needs a record that
    // outlives the row it describes, which does not exist yet -- a DM's
    // removal is therefore still invisible on the sheet.
    @Transactional
    public ResponseEntity<?> removeCharacterSpell(Long campaignId, Long characterId, Long spellId, Long userId,
                                                   Long classId) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_CHANGE);
        }

        // The guard above must run before this: it's a spell-row lookup, and
        // a stranger has to get 403, never a 400 that reveals the character
        // holds this spell through more than one class.
        CharacterSpell existing;
        if (classId == null) {
            Object rowOrError = resolveUnspecifiedRow(characterId, spellId);
            if (rowOrError instanceof ResponseEntity<?> error) {
                return error;
            }
            existing = (CharacterSpell) rowOrError;
        } else {
            Optional<CharacterSpell> found = characterSpellRepository
                    .findByCharacter_IdAndSpell_IdAndCharacterClass_Id(characterId, spellId, classId);
            if (found.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            existing = found.get();
        }
        characterSpellRepository.delete(existing);
        return ResponseEntity.ok().build();
    }

    // PATCH's three-state resolution (see CharacterSpellUpdateRequestDTO.classId):
    //   - null (key absent)      -> the unique row for (character, spell),
    //                                or 404/400 via resolveUnspecifiedRow.
    //   - Optional.empty()       -> the row with no class link.
    //   - Optional.of(classId)   -> exactly that class's row.
    // Returns either the resolved CharacterSpell or a ResponseEntity error,
    // same "Object accessOrError" idiom CharacterInventoryService uses.
    private Object resolveRowForPatch(Long characterId, Long spellId, Optional<Long> classId) {
        if (classId == null) {
            return resolveUnspecifiedRow(characterId, spellId);
        }
        Optional<CharacterSpell> found = classId.isEmpty()
                ? characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClassIsNull(characterId, spellId)
                : characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
                        characterId, spellId, classId.get());
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return found.get();
    }

    // Shared by PATCH and DELETE's "classId not specified" case: exactly one
    // row for (character, spell) -> that row; none -> 404 as before this
    // fix; more than one -> 400, never a silent pick (that could unprepare
    // or delete the wrong class's spell). This replaces the plain
    // findByCharacter_IdAndSpell_Id lookup that used to throw
    // IncorrectResultSizeDataAccessException (a 500) the moment a spell was
    // held through two classes.
    private Object resolveUnspecifiedRow(Long characterId, Long spellId) {
        List<CharacterSpell> rows = characterSpellRepository.findAllByCharacter_IdAndSpell_Id(characterId, spellId);
        if (rows.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (rows.size() > 1) {
            return badRequest(AMBIGUOUS_SPELL_ROW);
        }
        return rows.get(0);
    }

    // Plain Instant.now(), the codebase's only timestamp pattern (no Clock
    // bean, no @UpdateTimestamp anywhere).
    private static void recordChange(CharacterSpell row, Long userId) {
        row.setLastModifiedBy(userId);
        row.setLastModifiedAt(Instant.now());
    }

    CharacterSpellDTO toDto(CharacterSpell entity) {
        CharacterSpellDTO dto = new CharacterSpellDTO(entity.getId(), entity.getSpell().getId(),
                entity.getSpell().getName(), entity.isKnown(), entity.isPrepared());
        if (entity.getCharacterClass() != null) {
            dto.setClassId(entity.getCharacterClass().getId());
            dto.setClassName(entity.getCharacterClass().displayName());
        }
        dto.setLastModifiedBy(entity.getLastModifiedBy());
        dto.setLastModifiedAt(entity.getLastModifiedAt());
        return dto;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}

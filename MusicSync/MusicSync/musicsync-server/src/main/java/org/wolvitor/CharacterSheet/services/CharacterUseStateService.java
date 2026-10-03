package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterUseState;
import org.wolvitor.CharacterSheet.repos.CharacterFeatPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterUseStateRepository;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Inventory.services.CharacterInventoryService.CharacterAccess;
import org.wolvitor.dtos.CharacterSheet.RestRequestDTO;
import org.wolvitor.dtos.CharacterSheet.UseStateRequestDTO;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

// E2 sheet parity: per-character spent-use counters (CharacterUseState).
// Readable/writable under the same owner-or-DM rule as
// CharacterSpellService/CharacterInventoryService's write routes: the
// character's OWNER (player) or the campaign's DM -- never a plain member.
//
// Deliberate looseness (see task-2-brief.md): setUseState does NOT verify
// the referenced feature/spell effect is reachable from this character's
// classes/species/feats. Use-state is display state for the sheet -- a
// counter for something the character doesn't (or no longer) have is
// harmless clutter, not an integrity problem. The reachability walk belongs
// to whatever assembles the actions payload, not here.
@Service
@RequiredArgsConstructor
public class CharacterUseStateService {

    static final String FORBIDDEN_CHANGE =
            "only the character's owner or the campaign's DM can change this character's use state";
    static final String EXACTLY_ONE_SOURCE =
            "exactly one of featureId, spellEffectId, characterPickId and characterFeatPickId must be set";
    // B3a: counters owned by a picked spell (setPickUseState).
    static final String PICK_NOT_OWNED = "the pick does not belong to this character";
    static final String NOT_LIMITED_PICK = "useState is only tracked for picks of a LIMITED spell choice";
    static final String USED_WITHIN_PICK_USES = "used must be between 0 and ";
    static final String USED_NON_NEGATIVE = "used must be zero or a positive integer";
    static final String FEAT_NOT_OWNED = "characterFeatId does not belong to this character";
    static final String INVALID_REST_TYPE = "restType must be SHORT_REST, LONG_REST or DAWN";
    // M3: a spell effect's uses counter only exists for accessType ==
    // LIMITED (SpellEffect's own enforcement: maxUses/regainAt are both set
    // iff LIMITED) -- setting a counter on an ALWAYS_PREPARED/EXPANDED_LIST/
    // PERMANENT effect would create a CharacterUseState row the spellbook
    // never reads (SpellbookAssembler.grantedRow only consults usedByKey for
    // a LIMITED row), so it is rejected here instead. Features are
    // unaffected -- a Feature's regainAt/maxUses formula has no accessType
    // gate to check.
    static final String NOT_LIMITED_SPELL_EFFECT = "useState is only tracked for LIMITED spell effects";

    private final CharacterInventoryService characterInventoryService;
    private final CharacterUseStateRepository characterUseStateRepository;
    private final FeatureRepository featureRepository;
    private final SpellEffectRepository spellEffectRepository;
    private final CharacterFeatRepository characterFeatRepository;
    private final CharacterPickRepository characterPickRepository;
    private final CharacterFeatPickRepository characterFeatPickRepository;

    // Idempotent upsert: used:0 sets the row to 0, it never deletes it (a
    // character can zero out a counter and still see it on the sheet).
    @Transactional
    public ResponseEntity<?> setUseState(Long campaignId, Long userId, Long characterId, UseStateRequestDTO request) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_CHANGE);
        }
        Character character = access.character();

        boolean hasFeature = request.getFeatureId() != null;
        long owners = Stream.of(request.getFeatureId(), request.getSpellEffectId(), request.getCharacterPickId(),
                request.getCharacterFeatPickId()).filter(Objects::nonNull).count();
        if (owners != 1) {
            return badRequest(EXACTLY_ONE_SOURCE);
        }
        if (request.getUsed() == null || request.getUsed() < 0) {
            return badRequest(USED_NON_NEGATIVE);
        }
        if (request.getCharacterPickId() != null || request.getCharacterFeatPickId() != null) {
            return setPickUseState(character, request);
        }

        Feature feature = null;
        SpellEffect spellEffect = null;
        Optional<CharacterUseState> existing;
        if (hasFeature) {
            Optional<Feature> featureOptional = featureRepository.findById(request.getFeatureId());
            if (featureOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            feature = featureOptional.get();
            existing = request.getCharacterFeatId() != null
                    ? characterUseStateRepository.findByCharacter_IdAndFeature_IdAndCharacterFeat_Id(
                            characterId, feature.getId(), request.getCharacterFeatId())
                    : characterUseStateRepository.findByCharacter_IdAndFeature_IdAndCharacterFeatIsNull(
                            characterId, feature.getId());
        } else {
            Optional<SpellEffect> spellEffectOptional = spellEffectRepository.findById(request.getSpellEffectId());
            if (spellEffectOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            spellEffect = spellEffectOptional.get();
            if (spellEffect.getAccessType() != SpellAccessType.LIMITED) {
                return badRequest(NOT_LIMITED_SPELL_EFFECT);
            }
            existing = request.getCharacterFeatId() != null
                    ? characterUseStateRepository.findByCharacter_IdAndSpellEffect_IdAndCharacterFeat_Id(
                            characterId, spellEffect.getId(), request.getCharacterFeatId())
                    : characterUseStateRepository.findByCharacter_IdAndSpellEffect_IdAndCharacterFeatIsNull(
                            characterId, spellEffect.getId());
        }

        CharacterFeat characterFeat = null;
        if (request.getCharacterFeatId() != null) {
            Optional<CharacterFeat> characterFeatOptional = characterFeatRepository.findById(request.getCharacterFeatId());
            if (characterFeatOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            characterFeat = characterFeatOptional.get();
            if (!characterId.equals(characterFeat.getCharacter().getId())) {
                return badRequest(FEAT_NOT_OWNED);
            }
        }

        CharacterUseState row = existing.orElseGet(() -> new CharacterUseState(null, character, null, null, null, 0));
        row.setCharacter(character);
        row.setFeature(feature);
        row.setSpellEffect(spellEffect);
        row.setCharacterFeat(characterFeat);
        row.setUsed(request.getUsed());
        CharacterUseState saved = characterUseStateRepository.save(row);
        return ResponseEntity.ok(Map.of("used", saved.getUsed()));
    }

    // B3a S12: the counter of a picked spell, owned by the pick itself (a
    // class / subclass / species pick or a feat's pick), so two spells of one
    // choice count apart. Unlike the feature and effect counters above, the
    // pick must be this character's own; whether its choice is still open is
    // not checked (the same looseness as above). Only a LIMITED choice has
    // uses, and `used` stays within them. characterFeatId is not read.
    private ResponseEntity<?> setPickUseState(Character character, UseStateRequestDTO request) {
        CharacterPick pick = null;
        CharacterFeatPick featPick = null;
        Long ownerId;
        Feature choice;
        boolean spellPick;
        if (request.getCharacterPickId() != null) {
            Optional<CharacterPick> pickOptional = characterPickRepository.findById(request.getCharacterPickId());
            if (pickOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            pick = pickOptional.get();
            ownerId = pick.getCharacter().getId();
            choice = pick.getSelectionFeature();
            spellPick = pick.getSpell() != null;
        } else {
            Optional<CharacterFeatPick> pickOptional =
                    characterFeatPickRepository.findById(request.getCharacterFeatPickId());
            if (pickOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            featPick = pickOptional.get();
            ownerId = featPick.getCharacterFeat().getCharacter().getId();
            choice = featPick.getSelectionFeature();
            spellPick = featPick.getSpell() != null;
        }
        if (!character.getId().equals(ownerId)) {
            return badRequest(PICK_NOT_OWNED);
        }
        if (!spellPick || choice.getSpellAccess() != SpellChoiceAccess.LIMITED) {
            return badRequest(NOT_LIMITED_PICK);
        }
        int uses = choice.getSpellUses() == null ? 0 : choice.getSpellUses();
        if (request.getUsed() > uses) {
            return badRequest(USED_WITHIN_PICK_USES + uses);
        }

        Optional<CharacterUseState> existing = pick != null
                ? characterUseStateRepository.findByCharacterPick_Id(pick.getId())
                : characterUseStateRepository.findByCharacterFeatPick_Id(featPick.getId());
        CharacterUseState row = existing.orElseGet(() -> new CharacterUseState(null, character, null, null, null, 0));
        row.setCharacterPick(pick);
        row.setCharacterFeatPick(featPick);
        row.setUsed(request.getUsed());
        CharacterUseState saved = characterUseStateRepository.save(row);
        return ResponseEntity.ok(Map.of("used", saved.getUsed()));
    }

    // Deletes this character's counters whose owning Feature/SpellEffect
    // regainAt matches the rest taken. SHORT_REST clears SHORT_REST rows;
    // LONG_REST clears SHORT_REST and LONG_REST rows (a long rest includes a
    // short rest's worth of recovery); DAWN clears DAWN rows. A row whose
    // regainAt is null or NEVER is never cleared, by any rest. B3a: a picked
    // spell's counter follows its choice's spellRegainAt the same way.
    @Transactional
    public ResponseEntity<?> rest(Long campaignId, Long userId, Long characterId, RestRequestDTO request) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterAccess access = (CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return forbidden(FORBIDDEN_CHANGE);
        }

        Set<RegainAt> cleared = clearedRegainAts(request.getRestType());
        if (cleared == null) {
            return badRequest(INVALID_REST_TYPE);
        }

        List<CharacterUseState> rows = characterUseStateRepository.findByCharacter_Id(characterId);
        List<Long> toDelete = rows.stream()
                .filter(row -> matchesRest(row, cleared))
                .map(CharacterUseState::getId)
                .toList();
        if (!toDelete.isEmpty()) {
            characterUseStateRepository.deleteByCharacter_IdAndIdIn(characterId, toDelete);
        }
        return ResponseEntity.ok(Map.of("cleared", toDelete.size()));
    }

    private static Set<RegainAt> clearedRegainAts(RegainAt restType) {
        if (restType == RegainAt.SHORT_REST) {
            return EnumSet.of(RegainAt.SHORT_REST);
        }
        if (restType == RegainAt.LONG_REST) {
            return EnumSet.of(RegainAt.SHORT_REST, RegainAt.LONG_REST);
        }
        if (restType == RegainAt.DAWN) {
            return EnumSet.of(RegainAt.DAWN);
        }
        return null;
    }

    private static boolean matchesRest(CharacterUseState row, Set<RegainAt> cleared) {
        if (row.getFeature() != null) {
            return cleared.contains(row.getFeature().getRegainAt());
        }
        if (row.getSpellEffect() != null) {
            return cleared.contains(row.getSpellEffect().getRegainAt());
        }
        if (row.getCharacterPick() != null) {
            return cleared.contains(row.getCharacterPick().getSelectionFeature().getSpellRegainAt());
        }
        if (row.getCharacterFeatPick() != null) {
            return cleared.contains(row.getCharacterFeatPick().getSelectionFeature().getSpellRegainAt());
        }
        return false;
    }

    private static ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private static ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}

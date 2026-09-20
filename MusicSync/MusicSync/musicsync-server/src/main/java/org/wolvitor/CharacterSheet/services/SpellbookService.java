package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;

import java.util.Map;
import java.util.Optional;

// The route half of the spellbook read: the guards, and nothing else.
// SpellbookAssembler does the assembly.
//
// The guards are CharacterSpellService's, deliberately: this read is the
// aggregate of the same rows its routes write, and an owner-only spells
// route beside an owner-or-DM spellbook would be a difference with no
// rule behind it. (CharacterConditionService's read does let the DM in;
// if the DM should see a player's spellbook, that belongs in both places
// at once, not here alone.)
@Service
@RequiredArgsConstructor
public class SpellbookService {

    private final CharacterRepository characterRepository;
    private final SpellbookAssembler assembler;

    // Read-only transaction so the assembler's lazy associations resolve
    // inside one persistence context rather than one per repository call.
    @Transactional(readOnly = true)
    public ResponseEntity<?> getSpellbook(Long campaignId, Long characterId, Long userId) {
        Optional<Character> characterOptional = characterRepository.findById(characterId)
                .filter(character -> campaignId.equals(character.getCampaignId()));
        if (characterOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Character character = characterOptional.get();
        if (!character.getOwnerId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the character's owner can view this character's spellbook"));
        }
        return ResponseEntity.ok(assembler.assemble(character));
    }
}

package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellRequestDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CharacterSpellService {

    private final CharacterRepository characterRepository;
    private final SpellRepository spellRepository;
    private final CharacterSpellRepository characterSpellRepository;

    public ResponseEntity<?> listCharacterSpells(Long campaignId, Long characterId, Long userId) {
        Optional<Character> characterOptional = findInCampaign(campaignId, characterId);
        if (characterOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!characterOptional.get().getOwnerId().equals(userId)) {
            return forbidden("only the character's owner can manage its spells");
        }

        List<CharacterSpellDTO> dtos = characterSpellRepository.findByCharacter_Id(characterId).stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    public ResponseEntity<?> addCharacterSpell(Long campaignId, Long characterId, Long userId, CharacterSpellRequestDTO request) {
        Optional<Character> characterOptional = findInCampaign(campaignId, characterId);
        if (characterOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Character character = characterOptional.get();
        if (!character.getOwnerId().equals(userId)) {
            return forbidden("only the character's owner can manage its spells");
        }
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

        CharacterSpell saved = characterSpellRepository.save(
                new CharacterSpell(null, character, spellOptional.get(), request.getPrepared(), request.getKnown()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    public ResponseEntity<?> updateCharacterSpell(Long campaignId, Long characterId, Long spellId, Long userId,
                                                   CharacterSpellUpdateRequestDTO request) {
        Optional<Character> characterOptional = findInCampaign(campaignId, characterId);
        if (characterOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!characterOptional.get().getOwnerId().equals(userId)) {
            return forbidden("only the character's owner can manage its spells");
        }

        Optional<CharacterSpell> existingOptional = characterSpellRepository.findByCharacter_IdAndSpell_Id(characterId, spellId);
        if (existingOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterSpell existing = existingOptional.get();
        if (request.getKnown() != null) {
            existing.setKnown(request.getKnown());
        }
        if (request.getPrepared() != null) {
            existing.setPrepared(request.getPrepared());
        }
        CharacterSpell saved = characterSpellRepository.save(existing);
        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> removeCharacterSpell(Long campaignId, Long characterId, Long spellId, Long userId) {
        Optional<Character> characterOptional = findInCampaign(campaignId, characterId);
        if (characterOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!characterOptional.get().getOwnerId().equals(userId)) {
            return forbidden("only the character's owner can manage its spells");
        }

        Optional<CharacterSpell> existingOptional = characterSpellRepository.findByCharacter_IdAndSpell_Id(characterId, spellId);
        if (existingOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        characterSpellRepository.delete(existingOptional.get());
        return ResponseEntity.ok().build();
    }

    private Optional<Character> findInCampaign(Long campaignId, Long characterId) {
        return characterRepository.findById(characterId)
                .filter(character -> campaignId.equals(character.getCampaignId()));
    }

    CharacterSpellDTO toDto(CharacterSpell entity) {
        return new CharacterSpellDTO(entity.getId(), entity.getSpell().getId(), entity.getSpell().getName(),
                entity.isKnown(), entity.isPrepared());
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}

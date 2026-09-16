package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellRequestDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CharacterSpellServiceTest {

    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CharacterSpellRepository characterSpellRepository;

    private CharacterSpellService service() {
        return new CharacterSpellService(characterRepository, spellRepository, characterSpellRepository);
    }

    private Character character(Long id, Long campaignId, Long ownerId) {
        Character character = new Character();
        character.setId(id);
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);
        return character;
    }

    private Spell fireBolt(Long id, Long campaignId) {
        return new Spell(id, campaignId, "Fire Bolt", 0, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 120, AreaOfEffectShape.NONE, null, null, true, false, false,
                null, false, false, 0, DurationUnit.INSTANTANEOUS, "A mote of fire.", "");
    }

    @Test
    void addCharacterSpellByNonOwnerIsForbidden() {
        when(characterRepository.findById(1L)).thenReturn(Optional.of(character(1L, 1L, 99L)));

        ResponseEntity<?> response = service().addCharacterSpell(1L, 1L, 5L,
                new CharacterSpellRequestDTO(2L, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void addCharacterSpellWrongCampaignIs404() {
        when(characterRepository.findById(1L)).thenReturn(Optional.of(character(1L, 2L, 99L)));

        ResponseEntity<?> response = service().addCharacterSpell(1L, 1L, 99L,
                new CharacterSpellRequestDTO(2L, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void addCharacterSpellDuplicateIsConflict() {
        when(characterRepository.findById(1L)).thenReturn(Optional.of(character(1L, 1L, 99L)));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(fireBolt(2L, null)));
        when(characterSpellRepository.existsByCharacter_IdAndSpell_Id(1L, 2L)).thenReturn(true);

        ResponseEntity<?> response = service().addCharacterSpell(1L, 1L, 99L,
                new CharacterSpellRequestDTO(2L, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void addCharacterSpellSavesKnownAndPreparedSpell() {
        Character owner = character(1L, 1L, 99L);
        Spell spell = fireBolt(2L, null);
        when(characterRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(spell));
        when(characterSpellRepository.existsByCharacter_IdAndSpell_Id(1L, 2L)).thenReturn(false);
        when(characterSpellRepository.save(any())).thenReturn(new CharacterSpell(10L, owner, spell, true, true));

        ResponseEntity<?> response = service().addCharacterSpell(1L, 1L, 99L,
                new CharacterSpellRequestDTO(2L, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        CharacterSpellDTO body = (CharacterSpellDTO) response.getBody();
        assertThat(body.getSpellName()).isEqualTo("Fire Bolt");
        assertThat(body.isKnown()).isTrue();
        assertThat(body.isPrepared()).isTrue();
    }

    @Test
    void addCharacterSpellAcceptsSameCampaignHomebrewSpell() {
        Character owner = character(1L, 1L, 99L);
        Spell spell = fireBolt(2L, 1L);
        when(characterRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(spell));
        when(characterSpellRepository.existsByCharacter_IdAndSpell_Id(1L, 2L)).thenReturn(false);
        when(characterSpellRepository.save(any())).thenReturn(new CharacterSpell(10L, owner, spell, true, true));

        ResponseEntity<?> response = service().addCharacterSpell(1L, 1L, 99L,
                new CharacterSpellRequestDTO(2L, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void addCharacterSpellRejectsOtherCampaignHomebrewSpell() {
        Character owner = character(1L, 1L, 99L);
        Spell spell = fireBolt(2L, 2L);
        when(characterRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(spell));

        ResponseEntity<?> response = service().addCharacterSpell(1L, 1L, 99L,
                new CharacterSpellRequestDTO(2L, true, true));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void updateCharacterSpellAppliesOnlyProvidedFields() {
        Character owner = character(1L, 1L, 99L);
        Spell spell = fireBolt(2L, null);
        CharacterSpell existing = new CharacterSpell(10L, owner, spell, true, true);
        when(characterRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(characterSpellRepository.findByCharacter_IdAndSpell_Id(1L, 2L)).thenReturn(Optional.of(existing));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().updateCharacterSpell(1L, 1L, 2L, 99L,
                new CharacterSpellUpdateRequestDTO(null, false));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CharacterSpellDTO body = (CharacterSpellDTO) response.getBody();
        assertThat(body.isKnown()).isTrue();
        assertThat(body.isPrepared()).isFalse();
    }

    @Test
    void removeCharacterSpellDeletesIt() {
        Character owner = character(1L, 1L, 99L);
        Spell spell = fireBolt(2L, null);
        CharacterSpell existing = new CharacterSpell(10L, owner, spell, true, true);
        when(characterRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(characterSpellRepository.findByCharacter_IdAndSpell_Id(1L, 2L)).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().removeCharacterSpell(1L, 1L, 2L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(characterSpellRepository).delete(existing);
    }
}

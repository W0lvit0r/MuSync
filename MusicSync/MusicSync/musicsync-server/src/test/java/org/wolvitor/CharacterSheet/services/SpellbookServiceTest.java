package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The route's guards, which mirror CharacterSpellService's: the character
// must be in the campaign named in the path, and only its owner reads it.
@ExtendWith(MockitoExtension.class)
class SpellbookServiceTest {

    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private SpellbookAssembler assembler;

    private SpellbookService service() {
        return new SpellbookService(characterRepository, assembler);
    }

    private static Character character(Long campaignId, Long ownerId) {
        Character character = new Character();
        character.setId(7L);
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);
        return character;
    }

    @Test
    void aCharacterInAnotherCampaignIsNotFound() {
        when(characterRepository.findById(7L)).thenReturn(Optional.of(character(2L, 5L)));

        ResponseEntity<?> response = service().getSpellbook(1L, 7L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(assembler, never()).assemble(any());
    }

    @Test
    void anUnknownCharacterIsNotFound() {
        when(characterRepository.findById(7L)).thenReturn(Optional.empty());

        assertThat(service().getSpellbook(1L, 7L, 5L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void someoneElseThanTheOwnerIsForbidden() {
        when(characterRepository.findById(7L)).thenReturn(Optional.of(character(1L, 5L)));

        ResponseEntity<?> response = service().getSpellbook(1L, 7L, 6L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(assembler, never()).assemble(any());
    }

    @Test
    void theOwnerGetsTheAssembledSpellbook() {
        Character character = character(1L, 5L);
        SpellbookDTO book = new SpellbookDTO();
        when(characterRepository.findById(7L)).thenReturn(Optional.of(character));
        when(assembler.assemble(character)).thenReturn(book);

        ResponseEntity<?> response = service().getSpellbook(1L, 7L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(book);
    }
}

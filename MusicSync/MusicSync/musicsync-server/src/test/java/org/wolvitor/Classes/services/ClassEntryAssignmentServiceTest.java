package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Classes.ClassEntryAssignmentRequestDTO;
import org.wolvitor.dtos.Classes.ClassEntryDTO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClassEntryAssignmentServiceTest {

    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CharacterClassEntryRepository entryRepository;
    @Mock
    private CharacterClassRepository classRepository;

    private ClassEntryAssignmentService service() {
        return new ClassEntryAssignmentService(campaignRepository, entryRepository, classRepository);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private Character characterIn(Long campaignId, Long characterId, String name) {
        Character character = new Character();
        character.setId(characterId);
        character.setCampaignId(campaignId);
        character.setName(name);
        return character;
    }

    // --- list ---

    @Test
    void listCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().list(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().list(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void listReturnsEveryEntryOfTheCampaignsCharactersWithDisplayClassName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        CharacterClass linked = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class linkedEntry = new Class(20L, character, "Cleric", linked, 3, new ArrayList<>());
        Class unlinkedEntry = new Class(21L, character, "Blood Hunter", null, 1, new ArrayList<>());
        when(entryRepository.findByCharacter_CampaignIdOrderByIdAsc(1L))
                .thenReturn(List.of(linkedEntry, unlinkedEntry));

        ResponseEntity<?> response = service().list(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<ClassEntryDTO> body = (List<ClassEntryDTO>) response.getBody();
        assertThat(body).hasSize(2);
        ClassEntryDTO linkedDto = body.get(0);
        assertThat(linkedDto.getEntryId()).isEqualTo(20L);
        assertThat(linkedDto.getCharacterId()).isEqualTo(7L);
        assertThat(linkedDto.getCharacterName()).isEqualTo("Aria");
        assertThat(linkedDto.getEntryName()).isEqualTo("Cleric");
        assertThat(linkedDto.getLevel()).isEqualTo(3);
        assertThat(linkedDto.getClassId()).isEqualTo(10L);
        assertThat(linkedDto.getClassName()).isEqualTo("Cleric");
        ClassEntryDTO unlinkedDto = body.get(1);
        assertThat(unlinkedDto.getClassId()).isNull();
        assertThat(unlinkedDto.getClassName()).isEqualTo("Blood Hunter");
    }

    // --- assign ---

    @Test
    void assignCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void assignByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().assign(1L, 5L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignEntryNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(entryRepository.findById(20L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void assignEntryInAnotherCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character otherCampaignCharacter = characterIn(2L, 7L, "Aria");
        Class entry = new Class(20L, otherCampaignCharacter, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(entryRepository, never()).save(any());
    }

    // A defensive null-safety case, not a reachable production state (every
    // persisted Class row has a character via its NOT NULL FK) -- but the
    // filter predicate explicitly short-circuits on it (e.getCharacter() !=
    // null && ...), so this pins that down as a 404 rather than an NPE.
    @Test
    void assignEntryWithNoCharacterIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Class entry = new Class(20L, null, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignWithNullClassIdIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "classId is required"));
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignWithANullBodyIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "classId is required"));
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignToAGlobalClassSucceeds() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        when(classRepository.findById(10L)).thenReturn(Optional.of(global));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ClassEntryDTO body = (ClassEntryDTO) response.getBody();
        assertThat(body.getClassId()).isEqualTo(10L);
        assertThat(entry.getLinkedClass()).isSameAs(global);
    }

    @Test
    void assignToOwnHomebrewClassSucceeds() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        CharacterClass homebrew = new CharacterClass(11L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        when(classRepository.findById(11L)).thenReturn(Optional.of(homebrew));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(11L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entry.getLinkedClass()).isSameAs(homebrew);
    }

    @Test
    void assignToAnotherCampaignsClassIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        CharacterClass otherCampaignClass = new CharacterClass(12L, 2L, "Blood Hunter", new ArrayList<>());
        when(classRepository.findById(12L)).thenReturn(Optional.of(otherCampaignClass));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(12L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "classId must be a global class or a class of this campaign"));
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignToAMissingClassIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        when(classRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(999L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "classId must be a global class or a class of this campaign"));
        verify(entryRepository, never()).save(any());
    }

    // The saved entry keeps its original id -- so character_spells.character
    // _class_id and any prepared-caster counters keyed to this entry stay
    // attached -- rather than being replaced with a new row.
    @Test
    void assignmentKeepsTheEntrysIdAndSavesTheSameObject() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Character character = characterIn(1L, 7L, "Aria");
        Class entry = new Class(20L, character, "Cleric", null, 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        when(classRepository.findById(10L)).thenReturn(Optional.of(global));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        ArgumentCaptor<Class> captor = ArgumentCaptor.forClass(Class.class);
        verify(entryRepository).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(entry);
        assertThat(captor.getValue().getId()).isEqualTo(20L);
    }
}

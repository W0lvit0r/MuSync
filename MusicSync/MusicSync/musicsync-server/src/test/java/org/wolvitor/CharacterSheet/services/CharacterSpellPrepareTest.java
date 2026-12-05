package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Covers the PUT upsert route (prepareCharacterSpell): it creates the
// CharacterSpell when absent and flips prepared=true when present, always
// scoped to a specific class entry -- see task-4-brief.md.
@ExtendWith(MockitoExtension.class)
class CharacterSpellPrepareTest {

    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private InventoryItemRepository inventoryItemRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CharacterSpellRepository characterSpellRepository;

    // The real CharacterInventoryService over mocked repositories, so the
    // guard is the real owner-or-DM check. The campaign's DM (500) is
    // nobody these tests act as; CharacterSpellAccessTest covers the DM.
    private CharacterSpellService service() {
        User dm = new User(500L, "DM", "dm@example.invalid", null, null, true, null, null);
        lenient().when(campaignRepository.findById(1L)).thenReturn(Optional.of(
                new Campaign(1L, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        return new CharacterSpellService(new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository),
                spellRepository, characterSpellRepository);
    }

    private Class classEntry(Long id, String name) {
        Class entry = new Class();
        entry.setId(id);
        entry.setName(name);
        return entry;
    }

    private Character character(Long id, Long campaignId, Long ownerId, Class... classes) {
        Character character = new Character();
        character.setId(id);
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);
        character.setClasses(List.of(classes));
        return character;
    }

    private Spell fireBolt(Long id, Long campaignId) {
        return new Spell(id, campaignId, "Fire Bolt", 0, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 120, AreaOfEffectShape.NONE, null, null, true, false, false,
                null, false, false, 0, DurationUnit.INSTANTANEOUS, "A mote of fire.", "");
    }

    @Test
    void prepareWithNoExistingRowCreatesOneWithTheGivenClassLink() {
        Class wizard = classEntry(30L, "Wizard");
        Character owner = character(1L, 1L, 99L, wizard);
        Spell spell = fireBolt(2L, null);
        when(characterRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(owner));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(spell));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(1L, 2L, 30L))
                .thenReturn(Optional.empty());
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().prepareCharacterSpell(1L, 1L, 2L, 99L, 30L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<CharacterSpell> captor = ArgumentCaptor.forClass(CharacterSpell.class);
        verify(characterSpellRepository).save(captor.capture());
        CharacterSpell saved = captor.getValue();
        assertThat(saved.isKnown()).isTrue();
        assertThat(saved.isPrepared()).isTrue();
        assertThat(saved.getCharacterClass()).isEqualTo(wizard);

        CharacterSpellDTO body = (CharacterSpellDTO) response.getBody();
        assertThat(body.getClassId()).isEqualTo(30L);
    }

    @Test
    void prepareWithExistingRowForThatClassUpdatesItInsteadOfCreatingASecond() {
        Class wizard = classEntry(30L, "Wizard");
        Character owner = character(1L, 1L, 99L, wizard);
        Spell spell = fireBolt(2L, null);
        CharacterSpell existing = new CharacterSpell(10L, owner, spell, false, true);
        existing.setCharacterClass(wizard);
        when(characterRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(owner));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(spell));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(1L, 2L, 30L))
                .thenReturn(Optional.of(existing));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().prepareCharacterSpell(1L, 1L, 2L, 99L, 30L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(characterSpellRepository, times(1)).save(any());
        ArgumentCaptor<CharacterSpell> captor = ArgumentCaptor.forClass(CharacterSpell.class);
        verify(characterSpellRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(10L);
        assertThat(captor.getValue().isPrepared()).isTrue();
        assertThat(captor.getValue().isKnown()).isTrue();
    }

    @Test
    void preparingTheSameSpellThroughADifferentClassCreatesASecondRow() {
        Class wizard = classEntry(30L, "Wizard");
        Class cleric = classEntry(31L, "Cleric");
        Character owner = character(1L, 1L, 99L, wizard, cleric);
        Spell spell = fireBolt(2L, null);
        when(characterRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(owner));
        when(spellRepository.findById(2L)).thenReturn(Optional.of(spell));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(1L, 2L, 30L))
                .thenReturn(Optional.empty());
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(1L, 2L, 31L))
                .thenReturn(Optional.empty());
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> wizardResponse = service().prepareCharacterSpell(1L, 1L, 2L, 99L, 30L);
        ResponseEntity<?> clericResponse = service().prepareCharacterSpell(1L, 1L, 2L, 99L, 31L);

        assertThat(wizardResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(clericResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<CharacterSpell> captor = ArgumentCaptor.forClass(CharacterSpell.class);
        verify(characterSpellRepository, times(2)).save(captor.capture());
        List<CharacterSpell> saved = captor.getAllValues();
        assertThat(saved).extracting(CharacterSpell::getCharacterClass).containsExactly(wizard, cleric);
    }

    @Test
    void unpreparingLeavesTheRowInPlaceWithKnownUntouchedAndNeverDeletes() {
        Character owner = character(1L, 1L, 99L);
        Spell spell = fireBolt(2L, null);
        CharacterSpell existing = new CharacterSpell(10L, owner, spell, true, true);
        when(characterRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(owner));
        when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(1L, 2L)).thenReturn(List.of(existing));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().updateCharacterSpell(1L, 1L, 2L, 99L,
                new CharacterSpellUpdateRequestDTO(null, false, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CharacterSpellDTO body = (CharacterSpellDTO) response.getBody();
        assertThat(body.isKnown()).isTrue();
        assertThat(body.isPrepared()).isFalse();
        verify(characterSpellRepository, never()).delete(any());
    }

    @Test
    void classIdNotAmongTheCharactersClassEntriesIsRejectedWithA400() {
        Class wizard = classEntry(30L, "Wizard");
        Character owner = character(1L, 1L, 99L, wizard);
        when(characterRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(owner));

        ResponseEntity<?> response = service().prepareCharacterSpell(1L, 1L, 2L, 99L, 999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isInstanceOf(java.util.Map.class);
        @SuppressWarnings("unchecked")
        java.util.Map<String, String> body = (java.util.Map<String, String>) response.getBody();
        assertThat(body).containsKey("message");
        verify(characterSpellRepository, never()).save(any());
    }

    // task-4-brief.md asks, without asking for a fix, whether a null classId
    // reaching prepareCharacterSpell could make the class-scoped repository
    // lookup (findByCharacter_IdAndSpell_IdAndCharacterClass_Id) misbehave --
    // Hibernate might render a null parameter on that nested path as an
    // inner join that drops class-less rows rather than "IS NULL", which
    // would find nothing for an existing class-less row and insert a second
    // one. Factual answer, proven here: it can't happen. No class entry's id
    // ever equals null, so the membership guard just above the repository
    // call (`character.getClasses().stream().filter(entry ->
    // entry.getId().equals(classId))`) always comes back empty for a null
    // classId and 400s before the repository is ever touched -- classId
    // simply cannot reach that lookup as null through this route.
    @Test
    void nullClassIdIsRejectedByTheMembershipGuardBeforeTheRepositoryIsEverCalled() {
        Class wizard = classEntry(30L, "Wizard");
        Character owner = character(1L, 1L, 99L, wizard);
        when(characterRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(owner));

        ResponseEntity<?> response = service().prepareCharacterSpell(1L, 1L, 2L, 99L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(spellRepository, characterSpellRepository);
    }
}

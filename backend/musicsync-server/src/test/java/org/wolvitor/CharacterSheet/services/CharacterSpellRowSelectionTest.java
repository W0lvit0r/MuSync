package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// task-4-brief.md: since one spell can be held through two classes as two
// character_spells rows, PATCH and DELETE need to say WHICH row they mean.
// This class is the seven scenarios the brief calls out, minus the two that
// belong elsewhere (test 3, "one row, no classId key, works as today", is
// CharacterSpellServiceTest.updateCharacterSpellAppliesOnlyProvidedFields;
// test 7, the guard-before-lookup ordering, is
// CharacterSpellAccessTest.aStrangerOnASpellHeldThroughTwoClassesGetsForbiddenNotAmbiguous
// -- both were updated/added alongside this fix, not duplicated here).
@ExtendWith(MockitoExtension.class)
class CharacterSpellRowSelectionTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long CHARACTER_ID = 1L;
    private static final long SPELL_ID = 2L;
    private static final long OWNER_ID = 99L;
    private static final long WIZARD_ID = 30L;
    private static final long CLERIC_ID = 31L;
    private static final String AMBIGUOUS =
            "this spell is held through more than one class; say which with classId";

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
    // owner-or-DM guard that must run before the new ambiguity check is the
    // real one -- not a bypassed mock.
    private CharacterSpellService service() {
        User dm = new User(500L, "DM", "dm@example.invalid", null, null, true, null, null);
        lenient().when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        return new CharacterSpellService(new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository),
                spellRepository, characterSpellRepository);
    }

    private Character owner() {
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        return character;
    }

    private Spell fireBolt() {
        Spell spell = new Spell();
        spell.setId(SPELL_ID);
        spell.setName("Fire Bolt");
        return spell;
    }

    private Class classEntry(long id, String name) {
        Class entry = new Class();
        entry.setId(id);
        entry.setName(name);
        return entry;
    }

    private CharacterSpell row(long id, Character character, Class classEntry) {
        CharacterSpell row = new CharacterSpell(id, character, fireBolt(), true, true);
        row.setCharacterClass(classEntry);
        return row;
    }

    // --- 1. PATCH with an explicit classId touches only that class's row --

    @Test
    void patchWithClassIdChangesOnlyThatClassesRow() {
        Character character = owner();
        Class wizard = classEntry(WIZARD_ID, "Wizard");
        Class cleric = classEntry(CLERIC_ID, "Cleric");
        CharacterSpell viaWizard = row(10L, character, wizard);
        CharacterSpell viaCleric = row(11L, character, cleric);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
                CHARACTER_ID, SPELL_ID, WIZARD_ID)).thenReturn(Optional.of(viaWizard));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, OWNER_ID,
                new CharacterSpellUpdateRequestDTO(null, false, Optional.of(WIZARD_ID)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(viaWizard.isPrepared()).isFalse();
        assertThat(viaCleric.isPrepared()).isTrue();
        verify(characterSpellRepository, never()).findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
                CHARACTER_ID, SPELL_ID, CLERIC_ID);
    }

    // --- 2. PATCH with no classId key on an ambiguous spell: 400, nothing changes --

    @Test
    void patchWithNoClassIdKeyOnTwoRowsIsAmbiguous() {
        Character character = owner();
        Class wizard = classEntry(WIZARD_ID, "Wizard");
        Class cleric = classEntry(CLERIC_ID, "Cleric");
        CharacterSpell viaWizard = row(10L, character, wizard);
        CharacterSpell viaCleric = row(11L, character, cleric);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID))
                .thenReturn(List.of(viaWizard, viaCleric));

        ResponseEntity<?> response = service().updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, OWNER_ID,
                new CharacterSpellUpdateRequestDTO(null, false, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", AMBIGUOUS));
        assertThat(viaWizard.isPrepared()).isTrue();
        assertThat(viaCleric.isPrepared()).isTrue();
        verify(characterSpellRepository, never()).save(any());
    }

    // --- 4. "classId": null addresses the class-less row, not the classed one --

    @Test
    void patchWithExplicitNullClassIdChangesOnlyTheClasslessRow() {
        Character character = owner();
        Class wizard = classEntry(WIZARD_ID, "Wizard");
        CharacterSpell classless = row(10L, character, null);
        CharacterSpell viaWizard = row(11L, character, wizard);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClassIsNull(CHARACTER_ID, SPELL_ID))
                .thenReturn(Optional.of(classless));
        when(characterSpellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().updateCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, OWNER_ID,
                new CharacterSpellUpdateRequestDTO(null, false, Optional.empty()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(classless.isPrepared()).isFalse();
        assertThat(viaWizard.isPrepared()).isTrue();
        verify(characterSpellRepository, never()).findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
                any(), any(), any());
    }

    // --- 5. DELETE with classId removes only that class's row --------------

    @Test
    void deleteWithClassIdRemovesOnlyThatClassesRow() {
        Character character = owner();
        Class wizard = classEntry(WIZARD_ID, "Wizard");
        CharacterSpell viaWizard = row(10L, character, wizard);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        when(characterSpellRepository.findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
                CHARACTER_ID, SPELL_ID, WIZARD_ID)).thenReturn(Optional.of(viaWizard));

        ResponseEntity<?> response = service().removeCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, OWNER_ID,
                WIZARD_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(characterSpellRepository).delete(viaWizard);
        verify(characterSpellRepository, never()).findAllByCharacter_IdAndSpell_Id(any(), any());
    }

    // --- 6. DELETE with no classId on two rows: 400, neither is removed ----

    @Test
    void deleteWithNoClassIdOnTwoRowsIsAmbiguousAndDeletesNothing() {
        Character character = owner();
        Class wizard = classEntry(WIZARD_ID, "Wizard");
        Class cleric = classEntry(CLERIC_ID, "Cleric");
        CharacterSpell viaWizard = row(10L, character, wizard);
        CharacterSpell viaCleric = row(11L, character, cleric);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        when(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(CHARACTER_ID, SPELL_ID))
                .thenReturn(List.of(viaWizard, viaCleric));

        ResponseEntity<?> response = service().removeCharacterSpell(CAMPAIGN_ID, CHARACTER_ID, SPELL_ID, OWNER_ID,
                null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", AMBIGUOUS));
        verify(characterSpellRepository, never()).delete(any());
    }
}

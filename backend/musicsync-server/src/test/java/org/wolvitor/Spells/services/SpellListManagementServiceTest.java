package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Spells.SpellListClassesRequestDTO;
import org.wolvitor.dtos.Spells.SpellListDTO;
import org.wolvitor.dtos.Spells.SpellListRequestDTO;
import org.wolvitor.dtos.Spells.SpellListSpellsRequestDTO;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SpellListManagementServiceTest {

    @Mock
    private SpellListRepository spellListRepository;
    @Mock
    private CharacterClassRepository characterClassRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CampaignRepository campaignRepository;

    private SpellListManagementService service() {
        return new SpellListManagementService(spellListRepository,
                characterClassRepository, spellRepository, campaignRepository);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private SpellList emptyList(Long id, Long campaignId, String name) {
        return new SpellList(id, campaignId, name, new ArrayList<>(), new ArrayList<>());
    }

    @Test
    void createSpellListByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().createSpellList(1L, 5L, new SpellListRequestDTO("Standard Wizard List"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createSpellListDuplicateNameIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Standard Wizard List")).thenReturn(true);

        ResponseEntity<?> response = service().createSpellList(1L, 99L, new SpellListRequestDTO("Standard Wizard List"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void createSpellListSavesEmptyList() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Standard Wizard List")).thenReturn(false);
        when(spellListRepository.save(any())).thenReturn(emptyList(10L, 1L, "Standard Wizard List"));

        ResponseEntity<?> response = service().createSpellList(1L, 99L, new SpellListRequestDTO("Standard Wizard List"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        SpellListDTO body = (SpellListDTO) response.getBody();
        assertThat(body.getName()).isEqualTo("Standard Wizard List");
        assertThat(body.getClasses()).isEmpty();
    }

    // --- setClasses (D10: one class list, old shape rejected) -----------

    private static SpellListClassesRequestDTO classIds(List<Long> ids) {
        return new SpellListClassesRequestDTO(ids, null, null);
    }

    private static CharacterClass globalWizard() {
        CharacterClass wizard = new CharacterClass(3L, null, "Wizard", new ArrayList<>());
        wizard.setSourceKey("wizard");
        wizard.setCasterProgression(CasterProgression.FULL);
        return wizard;
    }

    private SpellList listWithClasses(CharacterClass... classes) {
        return new SpellList(10L, 1L, "Standard Wizard List", new ArrayList<>(List.of(classes)), new ArrayList<>());
    }

    @Test
    void setClassesRejectsUnknownClassId() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        when(characterClassRepository.findAllById(List.of(999L))).thenReturn(List.of());

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L, classIds(List.of(999L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellListRepository, never()).save(any());
    }

    @Test
    void setClassesRejectsAClassFromAnotherCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        CharacterClass otherCampaignClass = new CharacterClass(7L, 2L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findAllById(List.of(7L))).thenReturn(List.of(otherCampaignClass));

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L, classIds(List.of(7L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "one or more class ids are neither global classes nor classes of this campaign"));
        verify(spellListRepository, never()).save(any());
    }

    @Test
    void setClassesSavesAGlobalAndAnOwnHomebrewClass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        CharacterClass runeblade = new CharacterClass(7L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findAllById(List.of(3L, 7L))).thenReturn(List.of(globalWizard(), runeblade));
        when(spellListRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L, classIds(List.of(3L, 7L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SpellListDTO body = (SpellListDTO) response.getBody();
        assertThat(body.getClasses()).extracting(dto -> dto.getName()).containsExactly("Wizard", "Runeblade");
    }

    // D10: an old app still sends {globalClassIds, homebrewClassIds}. Read as
    // "no classIds", that would wipe the list; it must get a 400 instead
    // and leave the list's classes as they were.
    @Test
    void theOldRequestShapeIsRejectedAndTheListIsUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellList list = listWithClasses(globalWizard());
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(list));

        ResponseEntity<?> oldBoth = service().setClasses(1L, 99L, 10L,
                new SpellListClassesRequestDTO(null, List.of(), List.of()));
        ResponseEntity<?> oldGlobalOnly = service().setClasses(1L, 99L, 10L,
                new SpellListClassesRequestDTO(null, List.of(3L), null));
        ResponseEntity<?> oldHomebrewOnly = service().setClasses(1L, 99L, 10L,
                new SpellListClassesRequestDTO(null, null, List.of()));

        for (ResponseEntity<?> response : List.of(oldBoth, oldGlobalOnly, oldHomebrewOnly)) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody()).isEqualTo(Map.of("message",
                    "This app version is out of date. Update the app to edit spell-list classes."));
        }
        assertThat(list.getClasses()).extracting(CharacterClass::getName).containsExactly("Wizard");
        verify(spellListRepository, never()).save(any());
        verify(characterClassRepository, never()).findAllById(any());
    }

    @Test
    void missingClassIdsIsABadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellList list = listWithClasses(globalWizard());
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(list));

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L, new SpellListClassesRequestDTO());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "classIds is required"));
        assertThat(list.getClasses()).hasSize(1);
        verify(spellListRepository, never()).save(any());
    }

    // An explicit empty list is the new client clearing the classes -- the
    // one legitimate way to end up with none.
    @Test
    void anEmptyClassIdsListClearsTheClasses() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(listWithClasses(globalWizard())));
        when(characterClassRepository.findAllById(List.of())).thenReturn(List.of());
        when(spellListRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L, classIds(List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SpellListDTO) response.getBody()).getClasses()).isEmpty();
    }

    @Test
    void setSpellsRejectsSpellFromAnotherCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        Spell otherCampaignSpell = new Spell(4L, 2L, "Homebrew Blast", 1, SpellSchool.EVOCATION,
                CastingTime.ACTION, 1, RangeType.TOUCH, null, AreaOfEffectShape.NONE, null, null,
                true, false, false, null, false, false, 0, DurationUnit.INSTANTANEOUS, "desc", "");
        when(spellRepository.findAllById(List.of(4L))).thenReturn(List.of(otherCampaignSpell));

        ResponseEntity<?> response = service().setSpells(1L, 99L, 10L, new SpellListSpellsRequestDTO(List.of(4L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void setSpellsAcceptsGlobalAndOwnCampaignSpells() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        Spell globalSpell = new Spell(4L, null, "Fireball", 3, SpellSchool.EVOCATION,
                CastingTime.ACTION, 1, RangeType.RANGED, 150, AreaOfEffectShape.SPHERE, 20, null,
                true, true, true, "guano", false, false, 0, DurationUnit.INSTANTANEOUS, "desc", "");
        Spell ownCampaignSpell = new Spell(5L, 1L, "Homebrew Heal", 1, SpellSchool.EVOCATION,
                CastingTime.ACTION, 1, RangeType.TOUCH, null, AreaOfEffectShape.NONE, null, null,
                true, false, false, null, false, false, 0, DurationUnit.INSTANTANEOUS, "desc", "");
        when(spellRepository.findAllById(List.of(4L, 5L))).thenReturn(List.of(globalSpell, ownCampaignSpell));
        when(spellListRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().setSpells(1L, 99L, 10L, new SpellListSpellsRequestDTO(List.of(4L, 5L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SpellListDTO body = (SpellListDTO) response.getBody();
        assertThat(body.getSpells()).extracting(dto -> dto.getName())
                .containsExactlyInAnyOrder("Fireball", "Homebrew Heal");
    }

    @Test
    void setSpellsRejectsNullSpellIdWithoutHittingTheRepository() {
        // A body like {"spellIds": [4, null]} used to reach findAllById and
        // blow up with InvalidDataAccessApiUsageException (a 500).
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));

        List<Long> idsWithNull = new ArrayList<>();
        idsWithNull.add(4L);
        idsWithNull.add(null);

        ResponseEntity<?> response = service().setSpells(1L, 99L, 10L, new SpellListSpellsRequestDTO(idsWithNull));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellRepository, never()).findAllById(any());
    }

    @Test
    void setClassesRejectsNullClassIdWithoutHittingTheRepository() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));

        List<Long> idsWithNull = new ArrayList<>();
        idsWithNull.add(null);

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L,
                classIds(idsWithNull));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(characterClassRepository, never()).findAllById(any());
    }

    @Test
    void toDtoToleratesNullCollectionsOnTheEntity() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellList nullCollections = new SpellList(10L, 1L, "Standard Wizard List", null, null);
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(nullCollections));

        ResponseEntity<?> response = service().getSpellList(1L, 99L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SpellListDTO body = (SpellListDTO) response.getBody();
        assertThat(body.getClasses()).isEmpty();
        assertThat(body.getSpells()).isEmpty();
    }

    @Test
    void deleteSpellListByDmRemovesIt() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));

        ResponseEntity<?> response = service().deleteSpellList(1L, 99L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(spellListRepository).delete(any(SpellList.class));
    }
}

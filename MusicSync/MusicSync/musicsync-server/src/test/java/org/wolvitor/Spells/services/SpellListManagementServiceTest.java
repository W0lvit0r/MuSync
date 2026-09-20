package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SpellListManagementServiceTest {

    @Mock
    private SpellListRepository spellListRepository;
    @Mock
    private ClassDefinitionRepository classDefinitionRepository;
    @Mock
    private CharacterClassRepository characterClassRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CampaignRepository campaignRepository;

    private SpellListManagementService service() {
        return new SpellListManagementService(spellListRepository, classDefinitionRepository,
                characterClassRepository, spellRepository, campaignRepository);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private SpellList emptyList(Long id, Long campaignId, String name) {
        return new SpellList(id, campaignId, name, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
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
        assertThat(body.getGlobalClasses()).isEmpty();
    }

    @Test
    void setClassesRejectsUnknownGlobalClassId() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        when(classDefinitionRepository.findAllById(List.of(999L))).thenReturn(List.of());

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L,
                new SpellListClassesRequestDTO(List.of(999L), List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void setClassesRejectsHomebrewClassFromAnotherCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        when(classDefinitionRepository.findAllById(List.of())).thenReturn(List.of());
        CharacterClass otherCampaignClass = new CharacterClass(7L, 2L, "Runeblade", new ArrayList<>(), CasterProgression.NONE);
        when(characterClassRepository.findAllById(List.of(7L))).thenReturn(List.of(otherCampaignClass));

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L,
                new SpellListClassesRequestDTO(List.of(), List.of(7L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void setClassesSavesValidAssociations() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(emptyList(10L, 1L, "Standard Wizard List")));
        ClassDefinition wizard = new ClassDefinition(3L, "Wizard", new ArrayList<>(), null, CasterProgression.FULL);
        when(classDefinitionRepository.findAllById(List.of(3L))).thenReturn(List.of(wizard));
        CharacterClass runeblade = new CharacterClass(7L, 1L, "Runeblade", new ArrayList<>(), CasterProgression.NONE);
        when(characterClassRepository.findAllById(List.of(7L))).thenReturn(List.of(runeblade));
        when(spellListRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().setClasses(1L, 99L, 10L,
                new SpellListClassesRequestDTO(List.of(3L), List.of(7L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SpellListDTO body = (SpellListDTO) response.getBody();
        assertThat(body.getGlobalClasses()).extracting(dto -> dto.getName()).containsExactly("Wizard");
        assertThat(body.getHomebrewClasses()).extracting(dto -> dto.getName()).containsExactly("Runeblade");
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
                new SpellListClassesRequestDTO(idsWithNull, List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(classDefinitionRepository, never()).findAllById(any());
        verify(characterClassRepository, never()).findAllById(any());
    }

    @Test
    void toDtoToleratesNullCollectionsOnTheEntity() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellList nullCollections = new SpellList(10L, 1L, "Standard Wizard List", null, null, null);
        when(spellListRepository.findById(10L)).thenReturn(Optional.of(nullCollections));

        ResponseEntity<?> response = service().getSpellList(1L, 99L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SpellListDTO body = (SpellListDTO) response.getBody();
        assertThat(body.getGlobalClasses()).isEmpty();
        assertThat(body.getHomebrewClasses()).isEmpty();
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

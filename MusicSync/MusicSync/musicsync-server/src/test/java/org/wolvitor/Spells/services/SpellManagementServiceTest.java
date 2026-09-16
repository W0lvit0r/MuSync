package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellRequestDTO;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SpellManagementServiceTest {

    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private SpellListRepository spellListRepository;
    @Mock
    private CharacterSpellRepository characterSpellRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;

    private SpellManagementService service() {
        return new SpellManagementService(spellRepository, campaignRepository,
                spellListRepository, characterSpellRepository, spellEffectRepository);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private SpellRequestDTO fireballRequest() {
        return new SpellRequestDTO("Fireball", 3, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 150, AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0, DurationUnit.INSTANTANEOUS,
                "A bright streak...", "");
    }

    private Spell savedFireball(Long campaignId) {
        return new Spell(5L, campaignId, "Fireball", 3, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 150, AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0, DurationUnit.INSTANTANEOUS,
                "A bright streak...", "");
    }

    @Test
    void searchSpellsCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().searchSpells(1L, 99L, null, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchSpellsByNonMemberIsForbidden() {
        // campaignWithOwner's users list holds only the owner (99L), so 5L is
        // authenticated but not a member of this campaign.
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().searchSpells(1L, 5L, null, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(spellRepository, never()).findByCampaignIdIsNullOrCampaignId(any(), any());
    }

    @Test
    void searchSpellsFiltersByNameLevelAndSchool() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findByCampaignIdIsNullOrCampaignId(eq(1L), any())).thenReturn(List.of(savedFireball(null)));

        ResponseEntity<?> matching = service().searchSpells(1L, 99L, "fire", 3, SpellSchool.EVOCATION);
        ResponseEntity<?> nonMatching = service().searchSpells(1L, 99L, "fire", 1, null);

        assertThat(matching.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<SpellDTO> matchingBody = (List<SpellDTO>) matching.getBody();
        assertThat(matchingBody).hasSize(1);
        @SuppressWarnings("unchecked")
        List<SpellDTO> nonMatchingBody = (List<SpellDTO>) nonMatching.getBody();
        assertThat(nonMatchingBody).isEmpty();
    }

    @Test
    void createSpellByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().createSpell(1L, 5L, fireballRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createSpellDuplicateNameInCampaignIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(true);

        ResponseEntity<?> response = service().createSpell(1L, 99L, fireballRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void createSpellSavesAsHomebrewScopedToCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));

        ResponseEntity<?> response = service().createSpell(1L, 99L, fireballRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(spellRepository).save(argThat(spell -> spell.getCampaignId().equals(1L) && spell.getName().equals("Fireball")));
    }

    @Test
    void deleteSpellNotBelongingToCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(2L)));

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteSpellByDmRemovesHomebrewSpell() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        // Spell has no equals()/hashCode() override (identity equality, same as
        // every other entity in this codebase), so the stubbed instance must be
        // the exact same object passed to verify() -- matching the convention
        // used by ClassManagementServiceTest, SongRequestServiceTest, etc.
        Spell existing = savedFireball(1L);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(spellRepository).delete(existing);
    }

    @Test
    void deleteSpellReferencedBySpellListIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    @Test
    void deleteSpellKnownByACharacterIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(false);
        when(characterSpellRepository.existsBySpell_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    @Test
    void deleteSpellReferencedByAClassPassiveEffectIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(false);
        when(characterSpellRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(spellEffectRepository.existsBySpell_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }
}

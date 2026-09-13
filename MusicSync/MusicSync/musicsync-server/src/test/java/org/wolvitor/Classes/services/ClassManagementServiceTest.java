package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.enums.RegainAt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClassManagementServiceTest {

    @Mock
    private CharacterClassRepository characterClassRepository;
    @Mock
    private FeatureRepository featureRepository;
    @Mock
    private ActionRepository actionRepository;
    @Mock
    private CampaignRepository campaignRepository;

    private ClassManagementService service() {
        return new ClassManagementService(characterClassRepository, featureRepository, actionRepository, campaignRepository);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    // --- listClasses ---

    @Test
    void listClassesCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().listClasses(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listClassesByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().listClasses(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void listClassesByDmReturnsOnlyThatCampaignsClasses() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findByCampaignId(1L))
                .thenReturn(List.of(new CharacterClass(1L, 1L, "Barbarian", new ArrayList<>())));

        ResponseEntity<?> response = service().listClasses(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<ClassDTO> body = (List<ClassDTO>) response.getBody();
        assertThat(body).hasSize(1);
        assertThat(body.get(0).getName()).isEqualTo("Barbarian");
    }

    // --- getClass ---

    @Test
    void getClassWrongCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L))
                .thenReturn(Optional.of(new CharacterClass(5L, 2L, "Wizard", new ArrayList<>())));

        ResponseEntity<?> response = service().getClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- createClass ---

    @Test
    void createClassMissingNameIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO(""));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createClassDuplicateNameInSameCampaignIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(true);

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void createClassByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().createClass(1L, 5L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createClassSavesAndReturnsIt() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Barbarian")).thenReturn(false);
        when(characterClassRepository.save(any(CharacterClass.class)))
                .thenAnswer(inv -> {
                    CharacterClass c = inv.getArgument(0);
                    c.setId(10L);
                    return c;
                });

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getId()).isEqualTo(10L);
        assertThat(body.getName()).isEqualTo("Barbarian");
        assertThat(body.getCampaignId()).isEqualTo(1L);
        ArgumentCaptor<CharacterClass> captor = ArgumentCaptor.forClass(CharacterClass.class);
        verify(characterClassRepository).save(captor.capture());
        assertThat(captor.getValue().getCampaignId()).isEqualTo(1L);
    }

    // --- renameClass ---

    @Test
    void renameClassMissingIsNotFound() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().renameClass(1L, 99L, 5L, new ClassRequestDTO("New Name"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void renameClassUpdatesName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Berserker")).thenReturn(false);
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().renameClass(1L, 99L, 5L, new ClassRequestDTO("Berserker"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((ClassDTO) response.getBody()).getName()).isEqualTo("Berserker");
    }

    // --- deleteClass ---

    @Test
    void deleteClassByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().deleteClass(1L, 5L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(characterClassRepository, never()).delete(any());
    }

    @Test
    void deleteClassRemovesItAndCascadesToFeaturesViaOrphanRemoval() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(characterClassRepository).delete(existing);
    }

    // --- addFeature ---

    @Test
    void addFeatureInvalidLevelIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, new FeatureRequestDTO(0, "desc", null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addFeatureMaxUsesWithoutRegainAtIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, new FeatureRequestDTO(1, "Rage", 2, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addFeatureRegainAtWithoutMaxUsesIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, new FeatureRequestDTO(1, "Rage", null, RegainAt.LONG_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addFeatureSavesItUnderTheClassAndReturnsRefreshedClass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> {
            Feature f = inv.getArgument(0);
            f.setId(20L);
            return f;
        });

        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, new FeatureRequestDTO(1, "Rage", 2, RegainAt.LONG_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getFeatures()).hasSize(1);
        assertThat(body.getFeatures().get(0).getDescription()).isEqualTo("Rage");
        ArgumentCaptor<Feature> captor = ArgumentCaptor.forClass(Feature.class);
        verify(featureRepository).save(captor.capture());
        assertThat(captor.getValue().getCharacterClass()).isSameAs(clazz);
    }

    @Test
    void addFeatureClassNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, new FeatureRequestDTO(1, "Rage", null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- editFeature ---

    @Test
    void editFeatureNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().editFeature(1L, 99L, 5L, 20L, new FeatureRequestDTO(1, "Rage", null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void editFeatureUpdatesFieldsAndReturnsRefreshedClass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature existing = new Feature(20L, null, 1, "Rage", 2, RegainAt.LONG_REST, new ArrayList<>());
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>(List.of(existing)));
        existing.setCharacterClass(clazz);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().editFeature(1L, 99L, 5L, 20L, new FeatureRequestDTO(2, "Rage (updated)", 3, RegainAt.LONG_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getLevel()).isEqualTo(2);
        assertThat(existing.getDescription()).isEqualTo("Rage (updated)");
        assertThat(existing.getMaxUses()).isEqualTo(3);
    }

    // --- removeFeature ---

    @Test
    void removeFeatureNotInClassIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().removeFeature(1L, 99L, 5L, 20L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void removeFeatureDeletesItFromTheClassCollectionAndReturnsRefreshedClass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature existing = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>());
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>(List.of(existing)));
        existing.setCharacterClass(clazz);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().removeFeature(1L, 99L, 5L, 20L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((ClassDTO) response.getBody()).getFeatures()).isEmpty();
        assertThat(clazz.getFeatures()).isEmpty();
    }
}

package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.DamageRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.TimeUnit;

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
    @Mock
    private org.wolvitor.Spells.repos.SpellListRepository spellListRepository;

    private ClassManagementService service() {
        return new ClassManagementService(characterClassRepository, featureRepository, actionRepository,
                campaignRepository, spellListRepository);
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

    @Test
    void deleteClassReferencedBySpellListIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellListRepository.existsByHomebrewClasses_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(characterClassRepository, never()).delete(any());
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
        Feature existing = new Feature(20L, null, 1, "Rage", 2, RegainAt.LONG_REST, new ArrayList<>(), new ArrayList<>());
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
        Feature existing = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>(List.of(existing)));
        existing.setCharacterClass(clazz);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().removeFeature(1L, 99L, 5L, 20L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((ClassDTO) response.getBody()).getFeatures()).isEmpty();
        assertThat(clazz.getFeatures()).isEmpty();
    }

    private CharacterClass classWithFeature(Feature feature) {
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>(List.of(feature)));
        feature.setCharacterClass(clazz);
        return clazz;
    }

    // --- addAction ---

    @Test
    void addActionNonAttackWithDamageIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null,
                List.of(new DamageRequestDTO(DamageDie.D6, 1, null, DamageTypes.SLASHING)));

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addActionAttackMissingMainAbilityIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Reckless", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Greataxe Swing", null,
                null, 5, 1, TimeUnit.ROUNDS, List.of());

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addActionAttackWithMoreThanTwoDamagesIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Reckless", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Greataxe Swing", null,
                Ability.STR, 5, 1, TimeUnit.ROUNDS, List.of(
                        new DamageRequestDTO(DamageDie.D12, 1, null, DamageTypes.SLASHING),
                        new DamageRequestDTO(DamageDie.D6, 1, null, DamageTypes.FIRE),
                        new DamageRequestDTO(DamageDie.D4, 1, null, DamageTypes.ACID)));

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addActionSavesAttackActionWithDamagesAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Reckless", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> {
            Action a = inv.getArgument(0);
            a.setId(30L);
            return a;
        });

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Greataxe Swing", null,
                Ability.STR, 5, 1, TimeUnit.ROUNDS, List.of(new DamageRequestDTO(DamageDie.D12, 1, null, DamageTypes.SLASHING)));

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getFeatures().get(0).getActions()).hasSize(1);
        assertThat(body.getFeatures().get(0).getActions().get(0).getDamages()).hasSize(1);
        assertThat(body.getFeatures().get(0).getActions().get(0).isAttack()).isTrue();
    }

    @Test
    void addActionWithParentThatHasItsOwnParentIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Channel Divinity", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        Action grandparent = new Action(1L, feature, ActionType.ACTION, false, "Top", null, null, null, null, null, new ArrayList<>());
        Action parent = new Action(2L, feature, ActionType.ACTION, false, "Middle", grandparent, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(grandparent, parent)));
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.findById(2L)).thenReturn(Optional.of(parent));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "Leaf", 2L, null, null, null, null, List.of());

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addActionWithAttackParentIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Channel Divinity", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        Action attackParent = new Action(1L, feature, ActionType.ACTION, true, "Smite", null, Ability.STR, 5, 1, TimeUnit.ROUNDS, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(attackParent)));
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.findById(1L)).thenReturn(Optional.of(attackParent));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "Leaf", 1L, null, null, null, null, List.of());

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addActionUnderContainerParentSucceeds() {
        Feature feature = new Feature(20L, null, 2, "Channel Divinity", 1, RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        Action container = new Action(1L, feature, ActionType.ACTION, false, "Channel Divinity", null, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(container)));
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.findById(1L)).thenReturn(Optional.of(container));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> {
            Action a = inv.getArgument(0);
            a.setId(31L);
            return a;
        });

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "Turn Undead", 1L, null, null, null, null, List.of());

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    // --- removeAction ---

    @Test
    void removeActionDeletesItAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        Action action = new Action(30L, feature, ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(action)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().removeAction(1L, 99L, 5L, 20L, 30L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(feature.getActions()).isEmpty();
    }

    @Test
    void removeActionOrphansChildrenInsteadOfLeavingThemDangling() {
        Feature feature = new Feature(20L, null, 2, "Channel Divinity", 1, RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>());
        Action container = new Action(1L, feature, ActionType.ACTION, false, "Channel Divinity", null, null, null, null, null, new ArrayList<>());
        Action child = new Action(2L, feature, ActionType.ACTION, false, "Turn Undead", container, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(container, child)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().removeAction(1L, 99L, 5L, 20L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(feature.getActions()).containsExactly(child);
        assertThat(child.getParentAction()).isNull();
    }

    // --- editAction ---

    @Test
    void editActionNotFoundIs404() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, List.of());
        ResponseEntity<?> response = service().editAction(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void editActionUpdatesFieldsAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        Action action = new Action(30L, feature, ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(action)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Greataxe Swing", null,
                Ability.STR, 5, 1, TimeUnit.ROUNDS, List.of(new DamageRequestDTO(DamageDie.D12, 1, null, DamageTypes.SLASHING)));

        ResponseEntity<?> response = service().editAction(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(action.getActionType()).isEqualTo(ActionType.ACTION);
        assertThat(action.isAttack()).isTrue();
        assertThat(action.getDescription()).isEqualTo("Greataxe Swing");
        assertThat(action.getMainAbility()).isEqualTo(Ability.STR);
        assertThat(action.getDamages()).hasSize(1);
    }

    @Test
    void editActionTogglingBackToNonAttackClearsAttackOnlyFieldsAndDamages() {
        Feature feature = new Feature(20L, null, 1, "Reckless", null, null, new ArrayList<>(), new ArrayList<>());
        Action action = new Action(30L, feature, ActionType.ACTION, true, "Greataxe Swing", null,
                Ability.STR, 5, 1, TimeUnit.ROUNDS, new ArrayList<>(List.of(
                        new Damage(200L, null, DamageDie.D12, 1, null, DamageTypes.SLASHING))));
        feature.setActions(new ArrayList<>(List.of(action)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));

        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, List.of());

        ResponseEntity<?> response = service().editAction(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(action.isAttack()).isFalse();
        assertThat(action.getMainAbility()).isNull();
        assertThat(action.getRange()).isNull();
        assertThat(action.getDamages()).isEmpty();
    }

    @Test
    void editActionCannotMarkAttackWhileItHasChildren() {
        Feature feature = new Feature(20L, null, 2, "Channel Divinity", 1, RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>());
        Action container = new Action(1L, feature, ActionType.ACTION, false, "Channel Divinity", null, null, null, null, null, new ArrayList<>());
        Action child = new Action(2L, feature, ActionType.ACTION, false, "Turn Undead", container, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(container, child)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.existsByParentAction_Id(1L)).thenReturn(true);

        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Channel Divinity", null,
                Ability.WIS, 5, 1, TimeUnit.ROUNDS, List.of());

        ResponseEntity<?> response = service().editAction(1L, 99L, 5L, 20L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void editActionCannotBeReparentedWhileItHasItsOwnChildren() {
        Feature feature = new Feature(20L, null, 2, "Channel Divinity", 1, RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>());
        Action otherContainer = new Action(1L, feature, ActionType.ACTION, false, "Other Container", null, null, null, null, null, new ArrayList<>());
        Action container = new Action(2L, feature, ActionType.ACTION, false, "Channel Divinity", null, null, null, null, null, new ArrayList<>());
        Action child = new Action(3L, feature, ActionType.ACTION, false, "Turn Undead", container, null, null, null, null, new ArrayList<>());
        feature.setActions(new ArrayList<>(List.of(otherContainer, container, child)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.existsByParentAction_Id(2L)).thenReturn(true);

        // Trying to re-parent "container" (which already has "child" beneath
        // it) under "otherContainer" -- would create a 2-level-deep chain.
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "Channel Divinity", 1L, null, null, null, null, List.of());

        ResponseEntity<?> response = service().editAction(1L, 99L, 5L, 20L, 2L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}

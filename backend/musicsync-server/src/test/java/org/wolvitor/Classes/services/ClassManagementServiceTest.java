package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ClassCopyRequestDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassReplacesRequestDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetRowDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetsRequestDTO;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.DamageRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.ModificationEffectRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.dtos.Classes.SpellEffectRequestDTO;
import org.wolvitor.dtos.Classes.UpdateClassRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
    @Mock
    private PassiveRepository passiveRepository;
    @Mock
    private ModificationEffectRepository modificationEffectRepository;
    @Mock
    private ConditionEffectRepository conditionEffectRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;
    @Mock
    private org.wolvitor.Classes.repos.ProficiencyEffectRepository proficiencyEffectRepository;
    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CharacterClassEntryRepository characterClassEntryRepository;
    @Mock
    private ClassSpellBudgetRepository classSpellBudgetRepository;
    @Mock
    private org.wolvitor.Classes.repos.SubclassRepository subclassRepository;

    private final ImportAdjustmentService importAdjustmentService = spy(new ImportAdjustmentService(new SheetCalculator()));

    private ClassManagementService service() {
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        SubclassCatalog catalog = new SubclassCatalog(subclassRepository, characterClassRepository, characterClassEntryRepository);
        return new ClassManagementService(characterClassRepository, featureRepository, actionRepository,
                campaignRepository, spellListRepository, passiveRepository, characterClassEntryRepository,
                classSpellBudgetRepository, rules, new ClassCopier(),
                new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules,
                        catalog, skillDefinitionRepository, characterClassRepository),
                subclassRepository, catalog, importAdjustmentService,
                // No picks in these unit tests: the guard finds no problem.
                org.mockito.Mockito.mock(PickedPartGuards.class));
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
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

    @Test
    void listReturnsGlobalClassesFirstThenTheCampaignsOwn() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        CharacterClass runeblade = new CharacterClass(20L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findGlobalClasses()).thenReturn(List.of(cleric));
        when(characterClassRepository.findByCampaignId(1L)).thenReturn(List.of(runeblade));

        ResponseEntity<?> response = service().listClasses(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<ClassDTO> body = (List<ClassDTO>) response.getBody();
        assertThat(body).extracting(ClassDTO::getName).containsExactly("Cleric", "Runeblade");
        assertThat(body.get(0).getCampaignId()).isNull();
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

    @Test
    void getReturnsAGlobalClass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L))
                .thenReturn(Optional.of(new CharacterClass(10L, null, "Cleric", new ArrayList<>())));

        ResponseEntity<?> response = service().getClass(1L, 99L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // --- global classes are read-only in DM Space (class-model-merge Task 3) ---

    @Test
    void editingOrDeletingAGlobalClassIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L))
                .thenReturn(Optional.of(new CharacterClass(10L, null, "Cleric", new ArrayList<>())));
        FeatureRequestDTO featureRequest = new FeatureRequestDTO(1, "Rage", 2, RegainAt.LONG_REST);
        featureRequest.setKind(FeatureKind.GRANTED);
        featureRequest.setName("Rage");

        ResponseEntity<?> updateResponse = service().updateClass(1L, 99L, 10L, new UpdateClassRequestDTO("Cleric Homebrew", null));
        ResponseEntity<?> deleteResponse = service().deleteClass(1L, 99L, 10L);
        ResponseEntity<?> featureResponse = service().addFeature(1L, 99L, 10L, featureRequest);

        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(featureResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(characterClassRepository, never()).save(any());
        verify(characterClassRepository, never()).delete(any());
        verify(featureRepository, never()).save(any());
    }

    @Test
    void createRejectsAGlobalNameWithASuggestion() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findGlobalByNormalizedName("cleric"))
                .thenReturn(Optional.of(new CharacterClass(10L, null, "Cleric", new ArrayList<>())));

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO(" CLERIC "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).contains("Cleric (Homebrew)");
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void renameRejectsAGlobalName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Wizard", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.findGlobalByNormalizedName("cleric"))
                .thenReturn(Optional.of(new CharacterClass(10L, null, "Cleric", new ArrayList<>())));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO(" Cleric ", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).contains("Cleric (Homebrew)");
        verify(characterClassRepository, never()).save(any());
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
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "barbarian"))
                .thenReturn(Optional.of(new CharacterClass(6L, 1L, "Barbarian", new ArrayList<>())));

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
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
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
        verify(characterClassRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getCampaignId()).isEqualTo(1L);
    }

    @Test
    void creatingAClassBackLinksMatchingUnlinkedEntries() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenAnswer(inv -> {
                    CharacterClass c = inv.getArgument(0);
                    c.setId(10L);
                    return c;
                });
        org.wolvitor.CharacterSheet.entities.Class unlinkedEntry = new org.wolvitor.CharacterSheet.entities.Class();
        unlinkedEntry.setName("Barbarian");
        when(characterClassEntryRepository.findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L))
                .thenReturn(List.of(unlinkedEntry));

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<org.wolvitor.CharacterSheet.entities.Class> captor =
                ArgumentCaptor.forClass(org.wolvitor.CharacterSheet.entities.Class.class);
        verify(characterClassEntryRepository).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(unlinkedEntry);
        assertThat(captor.getValue().getLinkedClass()).isNotNull();
        assertThat(captor.getValue().getLinkedClass().getId()).isEqualTo(10L);
    }

    // D4: the back-link changes an imported character's active features, so
    // its adjustment rows are re-targeted; a native character is left alone.
    @Test
    void creatingAClassRetargetsImportedCharactersItBackLinks() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenAnswer(inv -> {
                    CharacterClass c = inv.getArgument(0);
                    c.setId(10L);
                    return c;
                });
        // DEX 14 -> derived initiative 2; the imported sheet showed 6.
        Character imported = new Character();
        imported.setImported(true);
        imported.setDexterity(14);
        imported.setInitiative(6);
        org.wolvitor.CharacterSheet.entities.Class importedEntry = new org.wolvitor.CharacterSheet.entities.Class();
        importedEntry.setName("Barbarian");
        importedEntry.setLevel(1);
        importedEntry.setCharacter(imported);
        imported.getClasses().add(importedEntry);
        importAdjustmentService.apply(imported, ImportedValues.fromStoredColumns(imported));
        Character derived = new Character();
        derived.setDexterity(14);
        derived.setInitiative(6);
        org.wolvitor.CharacterSheet.entities.Class derivedEntry = new org.wolvitor.CharacterSheet.entities.Class();
        derivedEntry.setName("Barbarian");
        derivedEntry.setLevel(1);
        derivedEntry.setCharacter(derived);
        derived.getClasses().add(derivedEntry);
        when(characterClassEntryRepository.findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L))
                .thenReturn(List.of(importedEntry, derivedEntry));
        SheetCalculator calculator = new SheetCalculator();
        assertThat(calculator.derive(imported).initiative().value()).isEqualTo(6);
        clearInvocations(importAdjustmentService);

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(importedEntry.getLinkedClass()).isNotNull();
        verify(importAdjustmentService).retargetIfImported(imported);
        verify(importAdjustmentService).retargetIfImported(derived);
        verify(importAdjustmentService, times(1)).apply(same(imported), any());
        verify(importAdjustmentService, never()).apply(same(derived), any());
        assertThat(calculator.derive(imported).initiative().value()).isEqualTo(6);
        assertThat(calculator.derive(derived).initiative().value()).isEqualTo(2);
        assertThat(derived.getValueModifications()).isEmpty();
    }

    @Test
    void creatingAClassDoesNotTouchEntriesInAnotherCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenAnswer(inv -> {
                    CharacterClass c = inv.getArgument(0);
                    c.setId(10L);
                    return c;
                });
        when(characterClassEntryRepository.findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L))
                .thenReturn(List.of());

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(characterClassEntryRepository).findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L);
        verify(characterClassEntryRepository, never()).save(any());
    }

    @Test
    void creatingAClassMatchesTheNameCaseInsensitively() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenAnswer(inv -> {
                    CharacterClass c = inv.getArgument(0);
                    c.setId(10L);
                    return c;
                });
        org.wolvitor.CharacterSheet.entities.Class unlinkedEntry = new org.wolvitor.CharacterSheet.entities.Class();
        unlinkedEntry.setName("barbarian");
        when(characterClassEntryRepository.findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L))
                .thenReturn(List.of(unlinkedEntry));

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(characterClassEntryRepository).save(unlinkedEntry);
        assertThat(unlinkedEntry.getLinkedClass()).isNotNull();
    }

    @Test
    void createStillRejectsASameCampaignDuplicateWith409() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "runeblade"))
                .thenReturn(Optional.of(new CharacterClass(6L, 1L, "Runeblade", new ArrayList<>())));

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Runeblade"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void createAcceptsANameUsedInAnotherCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenAnswer(inv -> {
                    CharacterClass c = inv.getArgument(0);
                    c.setId(10L);
                    return c;
                });

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("  Runeblade  "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getName()).isEqualTo("Runeblade");
        ArgumentCaptor<CharacterClass> captor = ArgumentCaptor.forClass(CharacterClass.class);
        verify(characterClassRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Runeblade");
    }

    // Two concurrent creates can both pass the in-memory nameProblem check
    // above before either commits -- the DB's classes_campaign_name_key
    // unique index is the real guard against the race, and saveAndFlush is
    // what lets its violation surface here instead of at some unrelated
    // later flush.
    @Test
    void createClassConcurrentDuplicateNameIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenThrow(new DataIntegrityViolationException("classes_campaign_name_key"));

        ResponseEntity<?> response = service().createClass(1L, 99L, new ClassRequestDTO("Barbarian"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "a class named 'Barbarian' already exists in this campaign"));
    }

    // --- updateClass ---
    // (formerly renameClass -- the route now also sets casterProgression,
    // so the method name was updated to describe what it actually does.)

    @Test
    void updateClassMissingIsNotFound() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("New Name", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void updateClassUpdatesName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("Berserker", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((ClassDTO) response.getBody()).getName()).isEqualTo("Berserker");
    }

    @Test
    void updateClassSetsCasterProgression() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        // No findGlobalByNormalizedName/findInCampaignByNormalizedName stubs:
        // both default to an empty Optional via Mockito, so nameProblem finds
        // no clash regardless of the unchanged name.
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L,
                new UpdateClassRequestDTO("Barbarian", CasterProgression.FULL));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getCasterProgression()).isEqualTo(CasterProgression.FULL);
        assertThat(((ClassDTO) response.getBody()).getCasterProgression()).isEqualTo(CasterProgression.FULL);
    }

    // Regression test: null casterProgression means "leave unchanged," not
    // "clear it." This is the exact shape the frontend's existing rename
    // flow sends (ClassList.tsx -> useClassesData.renameClass ->
    // classesService.renameClass PUTs only {name}), so if this ever
    // regresses to full-replace semantics, every rename of a class that
    // already had a progression set would silently wipe it and drop every
    // spell slot for characters of that class.
    @Test
    void updateClassOmittingCasterProgressionLeavesAPreviouslySetValueUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        existing.setCasterProgression(CasterProgression.FULL);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        // No findGlobalByNormalizedName/findInCampaignByNormalizedName stubs:
        // both default to an empty Optional via Mockito, so nameProblem finds
        // no clash regardless of the unchanged name.
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("Barbarian", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getCasterProgression()).isEqualTo(CasterProgression.FULL);
        assertThat(((ClassDTO) response.getBody()).getCasterProgression()).isEqualTo(CasterProgression.FULL);
    }

    // Pins the regression directly against the real frontend payload shape:
    // a rename-only request (name changed, casterProgression absent/null --
    // exactly what classesService.renameClass sends today) must change the
    // name and leave the progression untouched, not wipe it.
    @Test
    void updateClassWithOnlyNameSetChangesNameAndLeavesCasterProgressionUntouched() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        existing.setCasterProgression(CasterProgression.HALF);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("Berserker", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getName()).isEqualTo("Berserker");
        assertThat(body.getCasterProgression()).isEqualTo(CasterProgression.HALF);
        assertThat(existing.getName()).isEqualTo("Berserker");
        assertThat(existing.getCasterProgression()).isEqualTo(CasterProgression.HALF);
    }

    // --- updateClass rules fields (class-model-merge Task 4) ---

    @Test
    void updateSetsHitDieAndMainAbilities() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Runeblade", null);
        request.setHitDie(Die.D10);
        request.setMainAbilities(List.of(Ability.STR, Ability.INT));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getHitDie()).isEqualTo(Die.D10);
        assertThat(existing.getMainAbilities()).containsExactly(Ability.STR, Ability.INT);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getHitDie()).isEqualTo(Die.D10);
        assertThat(body.getMainAbilities()).containsExactly(Ability.STR, Ability.INT);
    }

    @Test
    void updateWithoutRulesKeysKeepsThem() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        existing.setHitDie(Die.D10);
        existing.setMainAbilities(new ArrayList<>(List.of(Ability.STR)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("Runeblade", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getHitDie()).isEqualTo(Die.D10);
        assertThat(existing.getMainAbilities()).containsExactly(Ability.STR);
    }

    // --- saving throws + spellcasting ability (derived sheet values, Task 3) ---

    @Test
    void updateClassSetsSavingThrowsAndSpellcastingAbility() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Runeblade", null);
        request.setSavingThrowProficiencies(List.of(Ability.WIS, Ability.CHA));
        request.setSpellcastingAbility(Ability.WIS);

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getSavingThrowProficiencies()).containsExactly(Ability.WIS, Ability.CHA);
        assertThat(body.getSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(existing.getSavingThrowProficiencies()).containsExactly(Ability.WIS, Ability.CHA);
    }

    @Test
    void updateClassWithOnlyANameLeavesSavesAndAbilityUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        existing.getSavingThrowProficiencies().addAll(List.of(Ability.STR, Ability.CON));
        existing.setSpellcastingAbility(Ability.INT);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("Runeblade", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getSavingThrowProficiencies()).containsExactly(Ability.STR, Ability.CON);
        assertThat(existing.getSpellcastingAbility()).isEqualTo(Ability.INT);
    }

    @Test
    void updateClassRejectsThreeSavingThrows() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Runeblade", null);
        request.setSavingThrowProficiencies(List.of(Ability.STR, Ability.DEX, Ability.CON));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "savingThrowProficiencies must hold at most two abilities"));
    }

    @Test
    void updateClassRejectsRepeatedSavingThrows() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Runeblade", null);
        request.setSavingThrowProficiencies(List.of(Ability.STR, Ability.STR));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "savingThrowProficiencies must not repeat or contain null"));
    }

    @Test
    void aRejectedSavingThrowListLeavesTheClassUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        existing.setCasterProgression(CasterProgression.HALF);
        existing.getSavingThrowProficiencies().add(Ability.STR);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Berserker", CasterProgression.FULL);
        request.setSpellcastingAbility(Ability.CHA);
        request.setSavingThrowProficiencies(new ArrayList<>(Arrays.asList(Ability.STR, null)));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(existing.getName()).isEqualTo("Barbarian");
        assertThat(existing.getCasterProgression()).isEqualTo(CasterProgression.HALF);
        assertThat(existing.getSavingThrowProficiencies()).containsExactly(Ability.STR);
        assertThat(existing.getSpellcastingAbility()).isNull();
        verify(characterClassRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateRejectsDuplicateOrNullMainAbilities() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Runeblade", null);
        request.setMainAbilities(List.of(Ability.STR, Ability.STR));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "mainAbilities must not repeat or contain null"));
        verify(characterClassRepository, never()).save(any());
    }

    // Regression test for the fix that replaced abilities.contains(null)
    // with abilities.stream().anyMatch(Objects::isNull) in updateClass: a
    // List.of(...)-backed list -- which is what the sibling test above uses
    // for the duplicate case -- throws NPE from contains(null) instead of
    // returning false, so that test alone can't prove the null-element path
    // still returns a clean 400 rather than blowing up with an
    // unhandled exception. Built with Arrays.asList, not List.of, because
    // List.of(...) itself rejects a null element at construction time.
    @Test
    void updateRejectsMainAbilitiesContainingANullElement() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        existing.setMainAbilities(new ArrayList<>(List.of(Ability.WIS)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Runeblade", null);
        request.setMainAbilities(new ArrayList<>(Arrays.asList(Ability.STR, null)));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "mainAbilities must not repeat or contain null"));
        assertThat(existing.getMainAbilities()).containsExactly(Ability.WIS);
        verify(characterClassRepository, never()).save(any());
    }

    // Regression test for the validate-before-mutate reorder: a 400 from
    // mainAbilities validation must leave every other field on the managed
    // entity exactly as it was found -- name and casterProgression included
    // -- rather than having already been mutated before the bad field was
    // discovered.
    @Test
    void updateClassBadMainAbilitiesLeavesNameAndCasterProgressionUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        existing.setCasterProgression(CasterProgression.HALF);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        UpdateClassRequestDTO request = new UpdateClassRequestDTO("Berserker", CasterProgression.FULL);
        request.setMainAbilities(new ArrayList<>(Arrays.asList(Ability.STR, Ability.STR)));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "mainAbilities must not repeat or contain null"));
        assertThat(existing.getName()).isEqualTo("Barbarian");
        assertThat(existing.getCasterProgression()).isEqualTo(CasterProgression.HALF);
        verify(characterClassRepository, never()).save(any());
        verify(characterClassRepository, never()).saveAndFlush(any());
    }

    // Two concurrent updates can both pass the in-memory nameProblem check
    // above before either commits -- same race as createClass, guarded the
    // same way by classes_campaign_name_key plus saveAndFlush.
    @Test
    void updateClassConcurrentDuplicateNameIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.saveAndFlush(any(CharacterClass.class)))
                .thenThrow(new DataIntegrityViolationException("classes_campaign_name_key"));

        ResponseEntity<?> response = service().updateClass(1L, 99L, 5L, new UpdateClassRequestDTO("Berserker", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "a class named 'Berserker' already exists in this campaign"));
    }

    // --- toDto casterProgression passthrough ---

    @Test
    void toDtoPassesThroughNullCasterProgressionWithoutCoercingToNone() {
        CharacterClass entity = new CharacterClass(5L, 1L, "Warlock", new ArrayList<>());

        ClassDTO dto = service().toDto(entity, List.of());

        assertThat(dto.getCasterProgression()).isNull();
    }

    @Test
    void toDtoPassesThroughAnExplicitlySetCasterProgression() {
        CharacterClass entity = new CharacterClass(5L, 1L, "Warlock", new ArrayList<>());
        entity.setCasterProgression(CasterProgression.PACT);

        ClassDTO dto = service().toDto(entity, List.of());

        assertThat(dto.getCasterProgression()).isEqualTo(CasterProgression.PACT);
    }

    // --- toDto rules fields (class-model-merge Task 3) ---

    @Test
    void toDtoMapsRulesFieldsAndSortsBudgetsByLevel() {
        CharacterClass replaces = new CharacterClass(1L, null, "Cleric", new ArrayList<>());
        CharacterClass entity = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        entity.setHitDie(Die.D8);
        entity.setMainAbilities(List.of(Ability.WIS));
        entity.setReplacesClass(replaces);
        ClassSpellBudget level3 = new ClassSpellBudget(null, entity, 3, 3, null);
        ClassSpellBudget level1 = new ClassSpellBudget(null, entity, 1, 2, null);

        ClassDTO dto = service().toDto(entity, List.of(level3, level1));

        assertThat(dto.getHitDie()).isEqualTo(Die.D8);
        assertThat(dto.getMainAbilities()).containsExactly(Ability.WIS);
        assertThat(dto.getReplacesClassId()).isEqualTo(1L);
        assertThat(dto.getBudgets()).extracting(ClassSpellBudgetRowDTO::getClassLevel).containsExactly(1, 3);
        assertThat(dto.getBudgets().get(0).getCantripsKnown()).isEqualTo(2);
    }

    @Test
    void toDtoLeavesReplacesClassIdNullWhenNotSet() {
        CharacterClass entity = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());

        ClassDTO dto = service().toDto(entity, List.of());

        assertThat(dto.getReplacesClassId()).isNull();
    }

    // --- setReplaces (class-model-merge Task 5, D8) ---

    @Test
    void setReplacesToAGlobalClassSucceeds() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(global));
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 10L)).thenReturn(Optional.empty());
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getReplacesClassId()).isEqualTo(10L);
        assertThat(homebrew.getReplacesClass()).isSameAs(global);
    }

    @Test
    void setReplacesWithNullClearsIt() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        homebrew.setReplacesClass(global);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(homebrew.getReplacesClass()).isNull();
        verify(characterClassRepository, never()).findByCampaignIdAndReplacesClass_Id(any(), any());
    }

    @Test
    void setReplacesWithANullBodyClearsIt() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        homebrew.setReplacesClass(global);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(homebrew.getReplacesClass()).isNull();
    }

    @Test
    void setReplacesTargetNotFoundIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(999L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "replacesClassId must be a global class"));
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void setReplacesTargetHomebrewIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        CharacterClass otherHomebrew = new CharacterClass(11L, 1L, "Blood Hunter", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.findById(11L)).thenReturn(Optional.of(otherHomebrew));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(11L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "replacesClassId must be a global class"));
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void setReplacesAlreadyReplacedByAnotherClassInCampaignIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Custom Cleric", new ArrayList<>());
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        CharacterClass otherHomebrew = new CharacterClass(6L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        otherHomebrew.setReplacesClass(global);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(global));
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 10L)).thenReturn(Optional.of(otherHomebrew));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "'Cleric (Homebrew)' already replaces Cleric in this campaign"));
        verify(characterClassRepository, never()).save(any());
    }

    // Re-saving the same class with the same target it already replaces is
    // not a clash with itself -- existing.getId().equals(classId) lets a
    // no-op update through instead of 400ing on its own prior state.
    @Test
    void setReplacesTargetAlreadyReplacedByThisSameClassIsAllowed() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass homebrew = new CharacterClass(5L, 1L, "Cleric (Homebrew)", new ArrayList<>());
        CharacterClass global = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        homebrew.setReplacesClass(global);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(global));
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 10L)).thenReturn(Optional.of(homebrew));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void setReplacesOnAGlobalClassIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L))
                .thenReturn(Optional.of(new CharacterClass(10L, null, "Cleric", new ArrayList<>())));

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 10L, new ClassReplacesRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void setReplacesCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().setReplaces(1L, 99L, 5L, new ClassReplacesRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void setReplacesByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().setReplaces(1L, 5L, 5L, new ClassReplacesRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(characterClassRepository, never()).save(any());
    }

    // --- setBudgets (class-model-merge Task 4) ---

    @Test
    void setBudgetsReplacesAllRows() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(classSpellBudgetRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        ClassSpellBudgetsRequestDTO request = new ClassSpellBudgetsRequestDTO(List.of(
                new ClassSpellBudgetRowDTO(1, 2, null),
                new ClassSpellBudgetRowDTO(2, 3, null)));

        ResponseEntity<?> response = service().setBudgets(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InOrder inOrder = inOrder(classSpellBudgetRepository);
        // Task 9: the class-budget replace deletes only the class's own
        // rows (subclass IS NULL) -- deleteByCharacterClass_Id alone would
        // also wipe any subclass-scoped rows under this class.
        inOrder.verify(classSpellBudgetRepository).deleteByCharacterClass_IdAndSubclassIsNull(5L);
        inOrder.verify(classSpellBudgetRepository).flush();
        inOrder.verify(classSpellBudgetRepository).saveAll(any());
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getBudgets()).extracting(ClassSpellBudgetRowDTO::getClassLevel).containsExactly(1, 2);
    }

    @Test
    void setBudgetsRejectsBadRows() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));

        List<ClassSpellBudgetsRequestDTO> badRequests = List.of(
                new ClassSpellBudgetsRequestDTO(List.of(new ClassSpellBudgetRowDTO(0, 1, null))),
                new ClassSpellBudgetsRequestDTO(List.of(new ClassSpellBudgetRowDTO(21, 1, null))),
                new ClassSpellBudgetsRequestDTO(List.of(
                        new ClassSpellBudgetRowDTO(1, 1, null), new ClassSpellBudgetRowDTO(1, 2, null))),
                new ClassSpellBudgetsRequestDTO(List.of(new ClassSpellBudgetRowDTO(1, -1, null))),
                new ClassSpellBudgetsRequestDTO(null));

        for (ClassSpellBudgetsRequestDTO badRequest : badRequests) {
            ResponseEntity<?> response = service().setBudgets(1L, 99L, 5L, badRequest);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        verify(classSpellBudgetRepository, never()).deleteByCharacterClass_IdAndSubclassIsNull(any());
    }

    @Test
    void setBudgetsOnAGlobalClassIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L))
                .thenReturn(Optional.of(new CharacterClass(10L, null, "Cleric", new ArrayList<>())));

        ResponseEntity<?> response = service().setBudgets(1L, 99L, 10L,
                new ClassSpellBudgetsRequestDTO(List.of(new ClassSpellBudgetRowDTO(1, 2, null))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(classSpellBudgetRepository, never()).deleteByCharacterClass_IdAndSubclassIsNull(any());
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
        when(spellListRepository.existsByClasses_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(characterClassRepository, never()).delete(any());
    }

    // Feats A6 / B3a: a Spells Selection of any root (feat, class, subclass,
    // species) filters by this class (features.spell_class_id is ON DELETE
    // RESTRICT) -- 409 rather than a 500.
    @Test
    void deleteClassUsedByASpellsSelectionIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(featureRepository.existsBySpellClass_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "a Spells Selection uses this class; change that Selection first"));
        verify(characterClassRepository, never()).delete(any());
    }

    // P1: subclasses.spell_list_class_id is ON DELETE RESTRICT -- 409 rather
    // than a 500.
    @Test
    void deleteClassNamedAsASubclassSpellListIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(subclassRepository.existsBySpellListClass_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "a subclass uses this class's spell list; change that subclass first"));
        verify(characterClassRepository, never()).delete(any());
    }

    // Subclasses Task 4: a class with subclasses can't be deleted without
    // orphaning them (subclasses.class_id has no ON DELETE CASCADE) --
    // 409 rather than letting Postgres throw a 500. Checked before the
    // class-entry-usage guard below, so this fires even when the class also
    // has entries using it.
    @Test
    void deletingAClassWithSubclassesIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Cleric", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(subclassRepository.existsByParentClass_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "this class has subclasses; delete them first"));
        verify(characterClassRepository, never()).delete(any());
        verify(characterClassEntryRepository, never()).countByLinkedClass_Id(any());
    }

    @Test
    void deletingAClassCharactersUseIs409WithTheCount() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassEntryRepository.countByLinkedClass_Id(5L)).thenReturn(2L);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "2 character class entries use this class; assign them to another class first"));
        verify(characterClassRepository, never()).delete(any());
        verify(classSpellBudgetRepository, never()).deleteByCharacterClass_Id(any());
    }

    @Test
    void deletingAnUnusedClassRemovesItsBudgetsToo() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass existing = new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(characterClassEntryRepository.countByLinkedClass_Id(5L)).thenReturn(0L);

        ResponseEntity<?> response = service().deleteClass(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        InOrder inOrder = inOrder(classSpellBudgetRepository, characterClassRepository);
        inOrder.verify(classSpellBudgetRepository).deleteByCharacterClass_Id(5L);
        inOrder.verify(characterClassRepository).delete(existing);
    }

    // --- addFeature ---

    @Test
    void addFeatureInvalidLevelIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        FeatureRequestDTO invalidLevelRequest = new FeatureRequestDTO(0, "desc", null, null);
        invalidLevelRequest.setKind(FeatureKind.GRANTED);
        invalidLevelRequest.setName("desc");
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, invalidLevelRequest);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addFeatureMaxUsesWithoutRegainAtIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        FeatureRequestDTO request = new FeatureRequestDTO(1, "Rage", 2, null);
        request.setKind(FeatureKind.GRANTED);
        request.setName("Rage");
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addFeatureRegainAtWithoutMaxUsesIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        FeatureRequestDTO request = new FeatureRequestDTO(1, "Rage", null, RegainAt.LONG_REST);
        request.setKind(FeatureKind.GRANTED);
        request.setName("Rage");
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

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

        FeatureRequestDTO request = new FeatureRequestDTO(1, "Rage", 2, RegainAt.LONG_REST);
        request.setKind(FeatureKind.GRANTED);
        request.setName("Rage");
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getFeatures()).hasSize(1);
        assertThat(body.getFeatures().get(0).getDescription()).isEqualTo("Rage");
        assertThat(body.getFeatures().get(0).getName()).isEqualTo("Rage");
        ArgumentCaptor<Feature> captor = ArgumentCaptor.forClass(Feature.class);
        verify(featureRepository).save(captor.capture());
        assertThat(captor.getValue().getCharacterClass()).isSameAs(clazz);
    }

    @Test
    void addFeatureClassNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.empty());

        FeatureRequestDTO request = new FeatureRequestDTO(1, "Rage", null, null);
        request.setKind(FeatureKind.GRANTED);
        request.setName("Rage");
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // A pre-D18 client that sends no kind is turned away before the class
    // lookup, like every other field validation (Subclasses A5).
    @Test
    void addFeatureWithoutAKindIsRejectedBeforeTheClassLookup() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        FeatureRequestDTO request = new FeatureRequestDTO(1, "Rage", null, null);
        request.setName("Rage");

        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "kind is required"));
        verify(characterClassRepository, never()).findById(any());
    }

    // --- addOption (Subclasses D2) ---

    @Test
    void addOptionReturnsCreatedWithTheOptionUnderItsChoice() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature choice = new Feature(20L, null, 1, "Pick a fighting style.", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setName("Fighting Style");
        choice.setKind(FeatureKind.CHOICE);
        choice.getPickCounts().add(new FeaturePickCount(1L, choice, 1, 1));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(classWithFeature(choice)));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> {
            Feature f = inv.getArgument(0);
            f.setId(21L);
            return f;
        });

        ResponseEntity<?> response = service().addOption(1L, 99L, 5L, 20L,
                new OptionRequestDTO("Archery", "+2 to ranged attack rolls.", null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getFeatures()).hasSize(1);
        assertThat(body.getFeatures().get(0).getOptions()).singleElement().satisfies(o -> {
            assertThat(o.getId()).isEqualTo(21L);
            assertThat(o.getName()).isEqualTo("Archery");
            assertThat(o.getKind()).isEqualTo(FeatureKind.OPTION);
            assertThat(o.getLevel()).isEqualTo(1);
        });
    }

    @Test
    void listClassesMapsFeatureKindAndPickCounts() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature choice = new Feature(20L, null, 3, "Pick maneuvers.", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setName("Maneuvers");
        choice.setKind(FeatureKind.CHOICE);
        choice.getPickCounts().add(new FeaturePickCount(1L, choice, 3, 3));
        choice.getPickCounts().add(new FeaturePickCount(2L, choice, 7, 5));
        when(characterClassRepository.findByCampaignId(1L)).thenReturn(List.of(classWithFeature(choice)));

        ResponseEntity<?> response = service().listClasses(1L, 99L);

        @SuppressWarnings("unchecked")
        List<ClassDTO> body = (List<ClassDTO>) response.getBody();
        FeatureDTO dto = body.get(0).getFeatures().get(0);
        assertThat(dto.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(dto.getPickCounts()).extracting(PickCountRowDTO::getLevel).containsExactly(3, 7);
        assertThat(dto.getPickCounts()).extracting(PickCountRowDTO::getPicks).containsExactly(3, 5);
        assertThat(dto.getOptions()).isEmpty();
    }

    // --- editFeature ---

    @Test
    void editFeatureNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass clazz = new CharacterClass(5L, 1L, "Barbarian", new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        FeatureRequestDTO request = new FeatureRequestDTO(1, "Rage", null, null);
        request.setKind(FeatureKind.GRANTED);
        request.setName("Rage");
        ResponseEntity<?> response = service().editFeature(1L, 99L, 5L, 20L, request);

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

        FeatureRequestDTO request = new FeatureRequestDTO(2, "Rage (updated)", 3, RegainAt.LONG_REST);
        request.setKind(FeatureKind.GRANTED);
        request.setName("Rage (updated)");
        ResponseEntity<?> response = service().editFeature(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getLevel()).isEqualTo(2);
        assertThat(existing.getDescription()).isEqualTo("Rage (updated)");
        assertThat(existing.getUsesFlat()).isEqualTo(3);
    }

    @Test
    void addingAFeatureWithoutANameIsRejected() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        FeatureRequestDTO request = new FeatureRequestDTO(1, "You fly into a rage.", null, null);
        request.setKind(FeatureKind.GRANTED);
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "name is required"));
    }

    @Test
    void addingAFeatureWithABlankNameIsRejected() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        FeatureRequestDTO request = new FeatureRequestDTO(1, "You fly into a rage.", null, null);
        request.setKind(FeatureKind.GRANTED);
        request.setName("   ");
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "name is required"));
    }

    @Test
    void addingAFeatureWithANameOverTheColumnLimitIsRejected() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        FeatureRequestDTO request = new FeatureRequestDTO(1, "You fly into a rage.", null, null);
        request.setKind(FeatureKind.GRANTED);
        request.setName("x".repeat(121));
        ResponseEntity<?> response = service().addFeature(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "name must be at most 120 characters"));
    }

    @Test
    void editingAFeatureStoresTheTrimmedName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature existing = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(classWithFeature(existing)));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));
        FeatureRequestDTO request = new FeatureRequestDTO(1, "You fly into a rage.", null, null);
        request.setKind(FeatureKind.GRANTED);
        request.setName("  Rage  ");

        service().editFeature(1L, 99L, 5L, 20L, request);

        assertThat(existing.getName()).isEqualTo("Rage");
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

        ResponseEntity<?> response = service().removeFeature(1L, 99L, 5L, 20L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((ClassDTO) response.getBody()).getFeatures()).isEmpty();
        assertThat(clazz.getFeatures()).isEmpty();
        verify(featureRepository).delete(existing);
    }

    // --- the Subclass Selection's level and existence while subclasses hang off it (D13) ---

    private Feature selectionFeature(long id, int level) {
        Feature selection = new Feature(id, null, level, "Pick an archetype", null, null, new ArrayList<>(), new ArrayList<>());
        selection.setName("Martial Archetype");
        selection.setKind(FeatureKind.SUBCLASS_SELECTION);
        return selection;
    }

    @Test
    void editFeatureRaisingTheSelectionAboveASubclassFeatureIsAConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature selection = selectionFeature(20L, 3);
        CharacterClass clazz = classWithFeature(selection);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        org.wolvitor.Classes.entities.Subclass subclass =
                new org.wolvitor.Classes.entities.Subclass(40L, clazz, 1L, "Champion");
        Feature subclassFeature = new Feature(41L, null, 3, "Improved Critical", null, null, new ArrayList<>(), new ArrayList<>());
        subclassFeature.setSubclass(subclass);
        subclass.getFeatures().add(subclassFeature);
        when(subclassRepository.findByParentClass_Id(5L)).thenReturn(List.of(subclass));

        FeatureRequestDTO request = new FeatureRequestDTO(5, "Pick an archetype", null, null);
        request.setKind(FeatureKind.SUBCLASS_SELECTION);
        request.setName("Martial Archetype");
        ResponseEntity<?> response = service().editFeature(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "the Subclass Selection can't be above level 3: a subclass feature starts there"));
        assertThat(selection.getLevel()).isEqualTo(3);
        verify(featureRepository, never()).save(any());
    }

    @Test
    void removeFeatureOfTheSelectionWhileTheClassHasSubclassesIsAConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Feature selection = selectionFeature(20L, 3);
        CharacterClass clazz = classWithFeature(selection);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(subclassRepository.existsByParentClass_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().removeFeature(1L, 99L, 5L, 20L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "this class has subclasses; delete them before removing its Subclass Selection"));
        assertThat(clazz.getFeatures()).containsExactly(selection);
        verify(featureRepository, never()).delete(any());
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
        request.setName("Rage");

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
        request.setName("Greataxe Swing");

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
        request.setName("Greataxe Swing");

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
        request.setName("Greataxe Swing");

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
        request.setName("Leaf");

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
        request.setName("Leaf");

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
        request.setName("Turn Undead");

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
        request.setName("Rage");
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
        request.setName("Greataxe Swing");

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
        request.setName("Rage");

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
        request.setName("Channel Divinity");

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
        request.setName("Channel Divinity");

        ResponseEntity<?> response = service().editAction(1L, 99L, 5L, 20L, 2L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // --- addPassive ---

    @Test
    void addPassiveMissingNameIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addPassive(1L, 99L, 5L, 20L, new PassiveRequestDTO("", "desc", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addPassiveMissingDescriptionIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addPassive(1L, 99L, 5L, 20L, new PassiveRequestDTO("Unarmored Defense", "", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addPassiveByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addPassive(1L, 5L, 5L, 20L, new PassiveRequestDTO("Unarmored Defense", "desc", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void addPassiveWithNonEmptyEffectsIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addPassive(1L, 99L, 5L, 20L,
                new PassiveRequestDTO("Unarmored Defense", "desc", List.of(modificationRequest())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addPassiveFeatureNotFoundIs404() {
        Feature otherFeature = new Feature(21L, null, 1, "Other", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(otherFeature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().addPassive(1L, 99L, 5L, 20L, new PassiveRequestDTO("Unarmored Defense", "desc", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void addPassiveSavesItUnderTheFeatureAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> {
            Passive p = inv.getArgument(0);
            p.setId(30L);
            return p;
        });

        ResponseEntity<?> response = service().addPassive(1L, 99L, 5L, 20L, new PassiveRequestDTO("Unarmored Defense", "AC bonus", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getFeatures().get(0).getPassives()).hasSize(1);
        assertThat(body.getFeatures().get(0).getPassives().get(0).getName()).isEqualTo("Unarmored Defense");
        assertThat(body.getFeatures().get(0).getPassives().get(0).getEffects()).isEmpty();
    }

    // --- editPassive ---

    @Test
    void editPassiveByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().editPassive(1L, 5L, 5L, 20L, 30L, new PassiveRequestDTO("Unarmored Defense", "desc", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void editPassiveNotFoundIs404() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().editPassive(1L, 99L, 5L, 20L, 30L, new PassiveRequestDTO("Unarmored Defense", "desc", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void editPassiveWithNonEmptyEffectsIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().editPassive(1L, 99L, 5L, 20L, 30L,
                new PassiveRequestDTO("Unarmored Defense", "desc", List.of(modificationRequest())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void editPassiveUpdatesFieldsAndReturnsRefreshedClass() {
        Passive passive = new Passive(30L, null, "Unarmored Defense", "old desc", new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>(List.of(passive)));
        passive.setFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().editPassive(1L, 99L, 5L, 20L, 30L, new PassiveRequestDTO("Unarmored Defense", "new desc", List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(passive.getDescription()).isEqualTo("new desc");
    }

    // --- removePassive ---

    @Test
    void removePassiveByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().removePassive(1L, 5L, 5L, 20L, 30L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void removePassiveNotFoundIs404() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().removePassive(1L, 99L, 5L, 20L, 30L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void removePassiveDeletesItFromTheFeatureCollectionAndReturnsRefreshedClass() {
        Passive passive = new Passive(30L, null, "Unarmored Defense", "desc", new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>(List.of(passive)));
        passive.setFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().removePassive(1L, 99L, 5L, 20L, 30L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(feature.getPassives()).isEmpty();
    }

    // --- toDto(Passive) effect mapping ---

    @Test
    void toDtoOnAPassiveConcatenatesAllThreeEffectListsInFixedOrder() {
        Passive passive = new Passive(30L, null, "Grab Bag", "desc", new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        ModificationEffect modification = new ModificationEffect();
        modification.setId(1L);
        modification.setPassive(passive);
        modification.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        modification.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        modification.setType(ModificationType.SET_BASE);
        modification.setValueSource(ValueSource.FLAT);
        modification.setFlatValue(10);
        modification.setLabel("Unarmored Defense");
        passive.setModificationEffects(new ArrayList<>(List.of(modification)));
        ConditionEffect condition = new ConditionEffect();
        condition.setId(2L);
        condition.setPassive(passive);
        passive.setConditionEffects(new ArrayList<>(List.of(condition)));
        SpellEffect spellEffect = new SpellEffect();
        spellEffect.setId(3L);
        spellEffect.setPassive(passive);
        passive.setSpellEffects(new ArrayList<>(List.of(spellEffect)));
        Feature feature = new Feature(20L, null, 1, "Grab Bag", null, null, new ArrayList<>(), new ArrayList<>(List.of(passive)));
        passive.setFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().getClass(1L, 99L, 5L);

        List<?> effects = ((ClassDTO) response.getBody()).getFeatures().get(0).getPassives().get(0).getEffects();
        assertThat(effects).hasSize(3);
        assertThat(effects.get(0)).isInstanceOf(org.wolvitor.dtos.Classes.ModificationEffectDTO.class);
        assertThat(effects.get(1)).isInstanceOf(org.wolvitor.dtos.Classes.ConditionEffectDTO.class);
        assertThat(effects.get(2)).isInstanceOf(org.wolvitor.dtos.Classes.SpellEffectDTO.class);
    }

    // --- addEffect: ModificationEffect validation ---

    private Passive passiveOnFeature(Feature feature) {
        Passive passive = new Passive(30L, feature, "Unarmored Defense", "desc", new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        passive.setFeature(feature);
        feature.setPassives(new ArrayList<>(List.of(passive)));
        return passive;
    }

    private ModificationEffectRequestDTO modificationRequest() {
        ModificationEffectRequestDTO request = new ModificationEffectRequestDTO();
        request.setEffectType(EffectType.MODIFICATION);
        request.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        request.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        request.setType(ModificationType.SET_BASE);
        request.setValueSource(ValueSource.FLAT);
        request.setFlatValue(10);
        request.setLabel("Unarmored Defense");
        return request;
    }

    @Test
    void addEffectModificationWrongNumberOfTargetSlotsIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setSavingThrowAbility(Ability.DEX); // now two slots set

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationSlotNotMatchingTargetTypeIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = new ModificationEffectRequestDTO();
        request.setEffectType(EffectType.MODIFICATION);
        request.setTargetType(ModificationTargetType.SAVING_THROW);
        request.setAdjustableValue(AdjustableValue.ARMOR_CLASS); // wrong slot for SAVING_THROW
        request.setType(ModificationType.BONUS);
        request.setValueSource(ValueSource.FLAT);
        request.setFlatValue(1);
        request.setLabel("Mismatch");

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationFlatValueWithoutFlatValueSourceIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setValueSource(ValueSource.ABILITY_MODIFIER);
        request.setSourceAbility(Ability.DEX);
        // flatValue is still set from modificationRequest() -- both set is invalid

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationMissingLabelIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setLabel("");

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationSkillTargetWithUnknownSkillDefinitionIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Expertise", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(skillDefinitionRepository.findById(999L)).thenReturn(Optional.empty());

        ModificationEffectRequestDTO request = new ModificationEffectRequestDTO();
        request.setEffectType(EffectType.MODIFICATION);
        request.setTargetType(ModificationTargetType.SKILL);
        request.setSkillDefinitionId(999L);
        request.setType(ModificationType.BONUS);
        request.setValueSource(ValueSource.PROFICIENCY_BONUS);
        request.setLabel("Expertise");

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationFlatMissingFlatValueIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setFlatValue(null);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationAbilityModifierMissingSourceAbilityIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setValueSource(ValueSource.ABILITY_MODIFIER);
        request.setFlatValue(null);
        // sourceAbility left null -- required for ABILITY_MODIFIER

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationProficiencyBonusWithFlatValueIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Expertise", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setValueSource(ValueSource.PROFICIENCY_BONUS);
        // flatValue still set from modificationRequest() -- must be omitted for PROFICIENCY_BONUS

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationProficiencyBonusWithSourceAbilityIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Expertise", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ModificationEffectRequestDTO request = modificationRequest();
        request.setValueSource(ValueSource.PROFICIENCY_BONUS);
        request.setFlatValue(null);
        request.setSourceAbility(Ability.DEX);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectModificationSavesItAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> {
            ModificationEffect e = inv.getArgument(0);
            e.setId(40L);
            return e;
        });

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getModificationEffects()).hasSize(1);
    }

    // --- addEffect: ConditionEffect validation ---

    @Test
    void addEffectConditionMissingConditionIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ConditionEffectRequestDTO request = new ConditionEffectRequestDTO();
        request.setEffectType(EffectType.CONDITION);
        request.setMode(ConditionEffectMode.IMMUNE);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectConditionMissingModeIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ConditionEffectRequestDTO request = new ConditionEffectRequestDTO();
        request.setEffectType(EffectType.CONDITION);
        request.setCondition(Conditions.POISONED);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectConditionSavesItAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(conditionEffectRepository.save(any(ConditionEffect.class))).thenAnswer(inv -> {
            ConditionEffect e = inv.getArgument(0);
            e.setId(40L);
            return e;
        });

        ConditionEffectRequestDTO request = new ConditionEffectRequestDTO();
        request.setEffectType(EffectType.CONDITION);
        request.setCondition(Conditions.POISONED);
        request.setMode(ConditionEffectMode.IMMUNE);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getConditionEffects()).hasSize(1);
    }

    // --- addEffect: SpellEffect validation ---

    @Test
    void addEffectSpellUnknownSpellIdIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(spellRepository.findById(999L)).thenReturn(Optional.empty());

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(999L);
        request.setAccessType(SpellAccessType.PERMANENT);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectSpellFromDifferentCampaignHomebrewIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        Spell otherCampaignSpell = new Spell();
        otherCampaignSpell.setId(7L);
        otherCampaignSpell.setCampaignId(2L);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(otherCampaignSpell));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.PERMANENT);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectSpellLimitedWithoutMaxUsesIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        Spell globalSpell = new Spell();
        globalSpell.setId(7L);
        globalSpell.setCampaignId(null);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.LIMITED);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectSpellPermanentWithMaxUsesIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        Spell globalSpell = new Spell();
        globalSpell.setId(7L);
        globalSpell.setCampaignId(null);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.PERMANENT);
        request.setMaxUses(1);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectSpellLimitedWithMaxUsesButMissingRegainAtIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        Spell globalSpell = new Spell();
        globalSpell.setId(7L);
        globalSpell.setCampaignId(null);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.LIMITED);
        request.setMaxUses(1);
        // regainAt left null -- required alongside maxUses for LIMITED

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectSpellPermanentWithRegainAtIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        Spell globalSpell = new Spell();
        globalSpell.setId(7L);
        globalSpell.setCampaignId(null);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.PERMANENT);
        request.setRegainAt(RegainAt.LONG_REST);
        // maxUses left null, but regainAt set -- both must be omitted for PERMANENT

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void addEffectSpellFromOwnCampaignHomebrewSavesItAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        Spell homebrewSpell = new Spell();
        homebrewSpell.setId(7L);
        homebrewSpell.setCampaignId(1L);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(homebrewSpell));
        when(spellEffectRepository.save(any(SpellEffect.class))).thenAnswer(inv -> {
            SpellEffect e = inv.getArgument(0);
            e.setId(40L);
            return e;
        });

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.LIMITED);
        request.setMaxUses(1);
        request.setRegainAt(RegainAt.LONG_REST);

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getSpellEffects()).hasSize(1);
    }

    // --- addEffect: passive/feature not found ---

    @Test
    void addEffectByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().addEffect(1L, 5L, 5L, 20L, 30L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void addEffectPassiveNotFoundIs404() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().addEffect(1L, 99L, 5L, 20L, 30L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- editEffect ---

    @Test
    void editEffectByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().editEffect(1L, 5L, 5L, 20L, 30L, "MODIFICATION", 40L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void editEffectMismatchedEffectTypeInPathAndBodyIsBadRequest() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "CONDITION", 40L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void editEffectUnknownEffectTypeInPathIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "NOT_A_TYPE", 40L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void editEffectNotFoundIs404() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "MODIFICATION", 999L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void editEffectUpdatesFieldsAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        ModificationEffect existing = new ModificationEffect();
        existing.setId(40L);
        existing.setPassive(passive);
        existing.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        existing.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        existing.setType(ModificationType.SET_BASE);
        existing.setValueSource(ValueSource.FLAT);
        existing.setFlatValue(9);
        existing.setLabel("old label");
        passive.setModificationEffects(new ArrayList<>(List.of(existing)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "MODIFICATION", 40L, modificationRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getFlatValue()).isEqualTo(10);
        assertThat(existing.getLabel()).isEqualTo("Unarmored Defense");
    }

    @Test
    void editEffectWrongEffectTypeInPathForAnExistingIdIsNotFoundAndLeavesTheRealEntityUntouched() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        ModificationEffect existing = new ModificationEffect();
        existing.setId(40L);
        existing.setPassive(passive);
        existing.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        existing.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        existing.setType(ModificationType.SET_BASE);
        existing.setValueSource(ValueSource.FLAT);
        existing.setFlatValue(10);
        existing.setLabel("Unarmored Defense");
        passive.setModificationEffects(new ArrayList<>(List.of(existing)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        // id 40 is a real ModificationEffect, but we ask for it as CONDITION
        ConditionEffectRequestDTO wrongTypeRequest = new ConditionEffectRequestDTO();
        wrongTypeRequest.setEffectType(EffectType.CONDITION);
        wrongTypeRequest.setCondition(Conditions.POISONED);
        wrongTypeRequest.setMode(ConditionEffectMode.IMMUNE);

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "CONDITION", 40L, wrongTypeRequest);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        // the real ModificationEffect must survive completely untouched
        assertThat(passive.getModificationEffects()).containsExactly(existing);
        assertThat(existing.getLabel()).isEqualTo("Unarmored Defense");
    }

    // --- removeEffect ---

    @Test
    void removeEffectByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().removeEffect(1L, 5L, 5L, 20L, 30L, "MODIFICATION", 40L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void removeEffectNotFoundIs404() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        passiveOnFeature(feature);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));

        ResponseEntity<?> response = service().removeEffect(1L, 99L, 5L, 20L, 30L, "MODIFICATION", 999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void removeEffectDeletesItAndReturnsRefreshedClass() {
        Feature feature = new Feature(20L, null, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        Passive passive = passiveOnFeature(feature);
        ModificationEffect existing = new ModificationEffect();
        existing.setId(40L);
        existing.setPassive(passive);
        passive.setModificationEffects(new ArrayList<>(List.of(existing)));
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().removeEffect(1L, 99L, 5L, 20L, 30L, "MODIFICATION", 40L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(passive.getModificationEffects()).isEmpty();
    }

    // --- requiresAttunement is item-only (MUSYNC-221) ---

    @Test
    void classActionsCantRequireAttunement() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        Action existing = new Action(30L, feature, ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, new ArrayList<>());
        feature.getActions().add(existing);
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, null);
        request.setName("Rage");
        request.setRequiresAttunement(true);

        ResponseEntity<?> added = service().addAction(1L, 99L, 5L, 20L, request);
        ResponseEntity<?> edited = service().editAction(1L, 99L, 5L, 20L, 30L, request);

        assertThat(added.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(added.getBody()).isEqualTo(Map.of("message", "requiresAttunement is only allowed on item actions"));
        assertThat(edited.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(edited.getBody()).isEqualTo(Map.of("message", "requiresAttunement is only allowed on item actions"));
        verify(actionRepository, never()).save(any());
    }

    @Test
    void classPassivesCantRequireAttunement() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        PassiveRequestDTO request = new PassiveRequestDTO("Tough", "Hard to hurt.", List.of());
        request.setRequiresAttunement(true);

        ResponseEntity<?> added = service().addPassive(1L, 99L, 5L, 20L, request);
        ResponseEntity<?> edited = service().editPassive(1L, 99L, 5L, 20L, 40L, request);

        assertThat(added.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(added.getBody()).isEqualTo(Map.of("message", "requiresAttunement is only allowed on item passives"));
        assertThat(edited.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(edited.getBody()).isEqualTo(Map.of("message", "requiresAttunement is only allowed on item passives"));
        verify(passiveRepository, never()).save(any());
    }

    @Test
    void requiresAttunementFalseIsAcceptedOnClassActions() {
        Feature feature = new Feature(20L, null, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        CharacterClass clazz = classWithFeature(feature);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Rage", null, null, null, null, null, null);
        request.setName("Rage");
        request.setRequiresAttunement(false);

        ResponseEntity<?> response = service().addAction(1L, 99L, 5L, 20L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    // --- copyClass (class-model-merge Task 6) ---

    private CharacterClass globalClericWithAFeature() {
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        cleric.setSourceKey("cleric");
        cleric.setHitDie(Die.D8);
        cleric.setMainAbilities(new ArrayList<>(List.of(Ability.WIS)));
        cleric.setCasterProgression(CasterProgression.FULL);
        Feature feature = new Feature(20L, cleric, 1, "Spellcasting", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName("Spellcasting");
        cleric.getFeatures().add(feature);
        return cleric;
    }

    @Test
    void copyClassWithNoNameCreatesAHomebrewReplacingTheGlobalWithItsBudgets() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = globalClericWithAFeature();
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(cleric));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));
        when(classSpellBudgetRepository.findByCharacterClass_IdAndSubclassIsNull(10L)).thenReturn(List.of(
                new ClassSpellBudget(1L, cleric, 1, 3, null),
                new ClassSpellBudget(2L, cleric, 2, 3, null)));
        when(classSpellBudgetRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().copyClass(1L, 99L, 10L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getName()).isEqualTo("Cleric (Homebrew)");
        assertThat(body.getCampaignId()).isEqualTo(1L);
        assertThat(body.getReplacesClassId()).isEqualTo(10L);
        assertThat(body.getHitDie()).isEqualTo(Die.D8);
        assertThat(body.getFeatures()).extracting(FeatureDTO::getName).containsExactly("Spellcasting");
        assertThat(body.getBudgets()).extracting(ClassSpellBudgetRowDTO::getClassLevel).containsExactly(1, 2);

        ArgumentCaptor<CharacterClass> saved = ArgumentCaptor.forClass(CharacterClass.class);
        verify(characterClassRepository).save(saved.capture());
        assertThat(saved.getValue()).isNotSameAs(cleric);
        assertThat(saved.getValue().getSourceKey()).isNull();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ClassSpellBudget>> budgets = ArgumentCaptor.forClass(List.class);
        verify(classSpellBudgetRepository).saveAll(budgets.capture());
        assertThat(budgets.getValue()).allSatisfy(b -> {
            assertThat(b.getId()).isNull();
            assertThat(b.getCharacterClass()).isSameAs(saved.getValue());
        });
        assertThat(budgets.getValue()).extracting(ClassSpellBudget::getCantripsKnown).containsExactly(3, 3);
    }

    @Test
    void copyClassWithABlankNameAlsoUsesTheHomebrewName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(globalClericWithAFeature()));
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "cleric (homebrew)"))
                .thenReturn(Optional.of(new CharacterClass(6L, 1L, "Cleric (Homebrew)", new ArrayList<>())));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));
        when(classSpellBudgetRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().copyClass(1L, 99L, 10L, new ClassCopyRequestDTO("  "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(((ClassDTO) response.getBody()).getName()).isEqualTo("Cleric (Homebrew 2)");
    }

    @Test
    void copyClassWhenTheCampaignAlreadyReplacesTheGlobalLeavesReplacesNull() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = globalClericWithAFeature();
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(cleric));
        CharacterClass existing = new CharacterClass(6L, 1L, "Priest", new ArrayList<>());
        existing.setReplacesClass(cleric);
        when(characterClassRepository.findByCampaignIdAndReplacesClass_Id(1L, 10L)).thenReturn(Optional.of(existing));
        when(characterClassRepository.save(any(CharacterClass.class))).thenAnswer(inv -> inv.getArgument(0));
        when(classSpellBudgetRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().copyClass(1L, 99L, 10L, new ClassCopyRequestDTO("Battle Priest"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body.getName()).isEqualTo("Battle Priest");
        assertThat(body.getReplacesClassId()).isNull();
    }

    @Test
    void copyClassWithAGlobalNameIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(globalClericWithAFeature()));
        when(characterClassRepository.findGlobalByNormalizedName("wizard"))
                .thenReturn(Optional.of(new CharacterClass(11L, null, "Wizard", new ArrayList<>())));

        ResponseEntity<?> response = service().copyClass(1L, 99L, 10L, new ClassCopyRequestDTO(" Wizard "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).contains("Wizard (Homebrew)");
        verify(characterClassRepository, never()).save(any());
        verify(classSpellBudgetRepository, never()).saveAll(any());
    }

    @Test
    void copyClassWithATakenCampaignNameIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(10L)).thenReturn(Optional.of(globalClericWithAFeature()));
        when(characterClassRepository.findInCampaignByNormalizedName(1L, "priest"))
                .thenReturn(Optional.of(new CharacterClass(6L, 1L, "Priest", new ArrayList<>())));

        ResponseEntity<?> response = service().copyClass(1L, 99L, 10L, new ClassCopyRequestDTO("Priest"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void copyClassOfAHomebrewClassIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(5L))
                .thenReturn(Optional.of(new CharacterClass(5L, 1L, "Runeblade", new ArrayList<>())));

        ResponseEntity<?> response = service().copyClass(1L, 99L, 5L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "only global classes can be copied"));
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void copyClassOfAnUnknownClassIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(characterClassRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().copyClass(1L, 99L, 999L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(characterClassRepository, never()).save(any());
    }

    @Test
    void copyClassCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().copyClass(1L, 99L, 10L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(characterClassRepository, never()).findById(any());
    }

    @Test
    void copyClassByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().copyClass(1L, 5L, 10L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(characterClassRepository, never()).save(any());
    }
}

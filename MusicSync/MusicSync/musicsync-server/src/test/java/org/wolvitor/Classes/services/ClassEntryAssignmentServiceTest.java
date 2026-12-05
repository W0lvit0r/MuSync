package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Classes.ClassEntryAssignmentRequestDTO;
import org.wolvitor.dtos.Classes.ClassEntryDTO;
import org.wolvitor.dtos.Classes.ClassEntrySubclassRequestDTO;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationType;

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
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.classFeature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.flat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onValue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.passive;

@ExtendWith(MockitoExtension.class)
class ClassEntryAssignmentServiceTest {

    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CharacterClassEntryRepository entryRepository;
    @Mock
    private CharacterClassRepository classRepository;
    @Mock
    private SubclassRepository subclassRepository;

    private final SheetCalculator calculator = new SheetCalculator();

    private ClassEntryAssignmentService service() {
        return new ClassEntryAssignmentService(campaignRepository, entryRepository, classRepository,
                new SubclassCatalog(subclassRepository, classRepository, entryRepository),
                new ImportAdjustmentService(calculator));
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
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

    // --- the subclass link (D12, A1) ---

    private Class entryLinkedTo(CharacterClass linked) {
        return new Class(20L, characterIn(1L, 7L, "Aria"), "Cleric", linked, 3, new ArrayList<>());
    }

    // D12: a subclass belongs to its class, so moving the entry to another
    // class drops the link. The imported subclass text stays (D16).
    @Test
    void assignToADifferentClassClearsTheLinkedSubclassAndKeepsItsName() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = entryLinkedTo(cleric);
        entry.setSubclassName("Life Domain");
        entry.setLinkedSubclass(new Subclass(70L, cleric, null, "Life Domain"));
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        CharacterClass wizard = new CharacterClass(11L, null, "Wizard", new ArrayList<>());
        when(classRepository.findById(11L)).thenReturn(Optional.of(wizard));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(11L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entry.getLinkedSubclass()).isNull();
        assertThat(entry.getSubclassName()).isEqualTo("Life Domain");
        ClassEntryDTO body = (ClassEntryDTO) response.getBody();
        assertThat(body.getSubclassId()).isNull();
        assertThat(body.getLinkedSubclassName()).isNull();
        assertThat(body.getSubclassName()).isEqualTo("Life Domain");
    }

    @Test
    void assignToTheSameClassKeepsTheLinkedSubclass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = entryLinkedTo(cleric);
        Subclass life = new Subclass(70L, cleric, null, "Life Domain");
        entry.setLinkedSubclass(life);
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        when(classRepository.findById(10L)).thenReturn(Optional.of(cleric));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entry.getLinkedSubclass()).isSameAs(life);
    }

    @Test
    void assignSubclassLinksASubclassOfTheEntrysClass() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = entryLinkedTo(cleric);
        entry.setSubclassName("Life Domain (Nox)");
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        Subclass life = new Subclass(70L, cleric, null, "Life Domain");
        when(subclassRepository.findByCampaignIdIsNull()).thenReturn(List.of(life));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(70L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entry.getLinkedSubclass()).isSameAs(life);
        verify(entryRepository).save(entry);
        ClassEntryDTO body = (ClassEntryDTO) response.getBody();
        assertThat(body.getSubclassId()).isEqualTo(70L);
        assertThat(body.getLinkedSubclassName()).isEqualTo("Life Domain");
        assertThat(body.getSubclassName()).isEqualTo("Life Domain (Nox)");
    }

    @Test
    void assignSubclassOfAnotherClassIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = entryLinkedTo(cleric);
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        CharacterClass wizard = new CharacterClass(11L, null, "Wizard", new ArrayList<>());
        // Cleric's own effective set is not empty, so this fails on the id
        // match, not merely on an empty set.
        when(subclassRepository.findByCampaignIdIsNull()).thenReturn(List.of(
                new Subclass(70L, cleric, null, "Life Domain"),
                new Subclass(71L, wizard, null, "School of Evocation")));

        ResponseEntity<?> response = service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(71L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "subclassId must be a subclass of Cleric in this campaign"));
        assertThat(entry.getLinkedSubclass()).isNull();
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignSubclassWithoutALinkedClassIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Class entry = entryLinkedTo(null);
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));

        ResponseEntity<?> response = service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(70L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "assign a class to this entry first"));
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignSubclassWithANullIdClearsTheLink() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = entryLinkedTo(cleric);
        entry.setLinkedSubclass(new Subclass(70L, cleric, null, "Life Domain"));
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entry.getLinkedSubclass()).isNull();
        verify(entryRepository).save(entry);
    }

    @Test
    void assignSubclassWithANullBodyIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entryLinkedTo(null)));

        ResponseEntity<?> response = service().assignSubclass(1L, 99L, 20L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "body is required"));
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignSubclassByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().assignSubclass(1L, 5L, 20L, new ClassEntrySubclassRequestDTO(70L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(entryRepository, never()).save(any());
    }

    @Test
    void assignSubclassToAnEntryOfAnotherCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Class entry = new Class(20L, characterIn(2L, 7L, "Aria"), "Cleric",
                new CharacterClass(10L, null, "Cleric", new ArrayList<>()), 3, new ArrayList<>());
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));

        ResponseEntity<?> response = service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(70L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(entryRepository, never()).save(any());
    }

    @Test
    void theListDtoCarriesTheSubclassFields() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class linked = entryLinkedTo(cleric);
        linked.setSubclassName("Life Domain (Nox)");
        linked.setLinkedSubclass(new Subclass(70L, cleric, null, "Life Domain"));
        Class imported = new Class(21L, characterIn(1L, 8L, "Bren"), "Cleric", cleric, 3, new ArrayList<>());
        imported.setSubclassName("Grave Domain");
        when(entryRepository.findByCharacter_CampaignIdOrderByIdAsc(1L)).thenReturn(List.of(linked, imported));

        @SuppressWarnings("unchecked")
        List<ClassEntryDTO> body = (List<ClassEntryDTO>) service().list(1L, 99L).getBody();

        assertThat(body.get(0).getSubclassId()).isEqualTo(70L);
        assertThat(body.get(0).getSubclassName()).isEqualTo("Life Domain (Nox)");
        assertThat(body.get(0).getLinkedSubclassName()).isEqualTo("Life Domain");
        assertThat(body.get(1).getSubclassId()).isNull();
        assertThat(body.get(1).getSubclassName()).isEqualTo("Grave Domain");
        assertThat(body.get(1).getLinkedSubclassName()).isNull();
    }

    // ---- D4: a link change re-targets an imported character's adjustments ----

    // DEX 14 -> derived initiative 2 (+ whatever the linked features add);
    // the imported sheet showed 6. The entry is on the character's list so
    // the calculator sees it. B2a D10: the imported flag is what marks it.
    private Class importedEntry(CharacterClass linked, Subclass subclass, boolean imported) {
        Character character = characterIn(1L, 7L, "Aria");
        character.setImported(imported);
        character.setDexterity(14);
        character.setInitiative(6);
        Class entry = new Class(20L, character, "Cleric", linked, 3, new ArrayList<>());
        entry.setLinkedSubclass(subclass);
        character.getClasses().add(entry);
        if (imported) {
            new ImportAdjustmentService(calculator).apply(character, ImportedValues.fromStoredColumns(character));
        }
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(entryRepository.findById(20L)).thenReturn(Optional.of(entry));
        when(entryRepository.save(any(Class.class))).thenAnswer(inv -> inv.getArgument(0));
        return entry;
    }

    // A level-1 GRANTED feature adding +3 to initiative.
    private static CharacterClass alertClass(Long id, String name) {
        CharacterClass cls = new CharacterClass(id, null, name, new ArrayList<>());
        classFeature(cls, "Alert", 1, passive("Alert",
                onValue(AdjustableValue.INITIATIVE, flat(ModificationType.BONUS, 3))));
        return cls;
    }

    private static Subclass alertSubclass(CharacterClass parent) {
        Subclass subclass = new Subclass(70L, parent, null, "Alert Domain");
        subclass.getFeatures().add(feature("Alert", 1, passive("Alert",
                onValue(AdjustableValue.INITIATIVE, flat(ModificationType.BONUS, 3)))));
        return subclass;
    }

    private int derivedInitiative(Class entry) {
        return calculator.derive(entry.getCharacter()).initiative().value();
    }

    @Test
    void linkingAClassKeepsAnImportedCharactersNumbers() { // D4
        Class entry = importedEntry(null, null, true);
        assertThat(derivedInitiative(entry)).isEqualTo(6);
        CharacterClass alert = alertClass(10L, "Cleric");
        when(classRepository.findById(10L)).thenReturn(Optional.of(alert));

        service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(entry.getLinkedClass()).isSameAs(alert);
        assertThat(derivedInitiative(entry)).isEqualTo(6);
    }

    @Test
    void linkingAClassLeavesANativeCharacterDerived() { // D4
        Class entry = importedEntry(null, null, false);
        when(classRepository.findById(10L)).thenReturn(Optional.of(alertClass(10L, "Cleric")));

        service().assign(1L, 99L, 20L, new ClassEntryAssignmentRequestDTO(10L));

        assertThat(derivedInitiative(entry)).isEqualTo(5);
        assertThat(entry.getCharacter().getValueModifications()).isEmpty();
    }

    @Test
    void linkingASubclassKeepsAnImportedCharactersNumbers() { // D4
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = importedEntry(cleric, null, true);
        Subclass alert = alertSubclass(cleric);
        when(subclassRepository.findByCampaignIdIsNull()).thenReturn(List.of(alert));

        service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(70L));

        assertThat(entry.getLinkedSubclass()).isSameAs(alert);
        assertThat(derivedInitiative(entry)).isEqualTo(6);
    }

    @Test
    void unlinkingASubclassKeepsAnImportedCharactersNumbers() { // D4
        CharacterClass cleric = new CharacterClass(10L, null, "Cleric", new ArrayList<>());
        Class entry = importedEntry(cleric, alertSubclass(cleric), true);
        assertThat(derivedInitiative(entry)).isEqualTo(6);

        service().assignSubclass(1L, 99L, 20L, new ClassEntrySubclassRequestDTO(null));

        assertThat(entry.getLinkedSubclass()).isNull();
        assertThat(derivedInitiative(entry)).isEqualTo(6);
    }
}

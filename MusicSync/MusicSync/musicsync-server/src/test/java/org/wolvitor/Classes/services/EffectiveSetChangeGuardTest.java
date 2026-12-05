package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.ClassReplacesRequestDTO;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Final-review fix (Important #1, #2): SubclassCatalog.effectiveSetChangeProblem
// through its two callers -- setReplaces (set, change, clear) and removing
// the Subclass Selection of a class that replaces a global one. The three
// rules: (a) no two subclasses with the same normalized name, (b) no
// subclass feature below the selection level, (c) no entry stranded on a
// subclass the class would stop offering.
@DataJpaTest
@Import({ClassManagementService.class, SubclassCatalog.class, FeatureTreeOperations.class,
        ActionPassiveRules.class, ClassCopier.class, org.wolvitor.CharacterSheet.services.ImportAdjustmentService.class,
        org.wolvitor.CharacterSheet.derived.SheetCalculator.class, PickedPartGuards.class, FeatPickRules.class,
        org.wolvitor.Spells.services.ClassSpellLists.class})
class EffectiveSetChangeGuardTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ClassManagementService service;
    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private FeatureRepository featureRepository;

    private User dm;
    private Campaign campaign;
    private CharacterClass globalCleric;
    private CharacterClass globalWizard;
    private Subclass lifeDomain;

    // Global Cleric (selection at 1, "Life Domain" with a level-1 feature)
    // and global Wizard (selection at 2, "School of Evocation" with a
    // level-2 feature).
    @BeforeEach
    void seed() {
        dm = entityManager.persist(new User(null, "DM", "dm@shrink-guard.invalid", null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Shrink Guard Campaign", "code-sg-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Shrink Guard Campaign", false)));

        globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        lifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        addSubclassFeature(lifeDomain, "Disciple of Life", 1);

        globalWizard = persistClass(null, "Wizard");
        addSelectionFeature(globalWizard, "Arcane Tradition", 2);
        Subclass evocation = persistSubclass(globalWizard, null, "School of Evocation");
        addSubclassFeature(evocation, "Evocation Savant", 2);
    }

    private CharacterClass persistClass(Long campaignId, String name) {
        return entityManager.persist(new CharacterClass(null, campaignId, name, new ArrayList<>()));
    }

    private Feature addSelectionFeature(CharacterClass cls, String name, int level) {
        Feature feature = new Feature(null, cls, level, name + " description", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(name);
        feature.setKind(FeatureKind.SUBCLASS_SELECTION);
        return entityManager.persist(feature);
    }

    private Subclass persistSubclass(CharacterClass parent, Long campaignId, String name) {
        return entityManager.persist(new Subclass(null, parent, campaignId, name));
    }

    private void addSubclassFeature(Subclass subclass, String name, int level) {
        Feature feature = new Feature(null, null, level, name + " description", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(name);
        feature.setSubclass(subclass);
        entityManager.persist(feature);
    }

    private CharacterClass homebrew(String name, CharacterClass replaces, Integer selectionLevel) {
        CharacterClass cls = persistClass(campaign.getId(), name);
        cls.setReplacesClass(replaces);
        if (selectionLevel != null) {
            addSelectionFeature(cls, name + " Path", selectionLevel);
        }
        return cls;
    }

    private void linkEntry(CharacterClass cls, Subclass subclass) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName("Character of " + subclass.getName());
        entityManager.persist(character);
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName(cls.getName());
        entry.setLinkedClass(cls);
        entry.setLinkedSubclass(subclass);
        entityManager.persist(entry);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private ResponseEntity<?> setReplaces(CharacterClass cls, CharacterClass target) {
        return service.setReplaces(campaign.getId(), dm.getId(), cls.getId(),
                new ClassReplacesRequestDTO(target == null ? null : target.getId()));
    }

    private Long replacesIdAfter(CharacterClass cls) {
        flushAndClear();
        CharacterClass reloaded = characterClassRepository.findById(cls.getId()).orElseThrow();
        return reloaded.getReplacesClass() == null ? null : reloaded.getReplacesClass().getId();
    }

    private static void assertConflict(ResponseEntity<?> response, String message) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(((Map<?, ?>) response.getBody()).get("message")).isEqualTo(message);
    }

    // --- (a) name clash ---

    @Test
    void settingReplacesIsConflictWhenAnInheritedSubclassClashesWithAnOwnOne() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", null, 1);
        persistSubclass(cls, campaign.getId(), " life DOMAIN");
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalCleric);

        assertConflict(response, "changing this would give Cleric (Homebrew) two subclasses named 'Life Domain'");
        assertThat(replacesIdAfter(cls)).isNull();
    }

    @Test
    void changingReplacesIsConflictWhenAnInheritedSubclassClashesWithAnOwnOne() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalWizard, 1);
        persistSubclass(cls, campaign.getId(), "Life Domain");
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalCleric);

        assertConflict(response, "changing this would give Cleric (Homebrew) two subclasses named 'Life Domain'");
        assertThat(replacesIdAfter(cls)).isEqualTo(globalWizard.getId());
    }

    // --- (b) subclass feature below the selection level ---

    @Test
    void settingReplacesIsConflictWhenAnInheritedSubclassHasAFeatureBelowTheSelection() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", null, 3);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalCleric);

        assertConflict(response, "the Subclass Selection is at level 3 but 'Life Domain' has a feature at level 1");
        assertThat(replacesIdAfter(cls)).isNull();
    }

    @Test
    void changingReplacesIsConflictWhenAnInheritedSubclassHasAFeatureBelowTheSelection() {
        CharacterClass cls = homebrew("Caster (Homebrew)", globalWizard, 2);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalCleric);

        assertConflict(response, "the Subclass Selection is at level 2 but 'Life Domain' has a feature at level 1");
        assertThat(replacesIdAfter(cls)).isEqualTo(globalWizard.getId());
    }

    // --- (c) stranded entries ---

    @Test
    void changingReplacesIsConflictWhenAnEntryUsesAnInheritedSubclass() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalCleric, 1);
        linkEntry(cls, lifeDomain);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalWizard);

        assertConflict(response, "1 character class entry uses a subclass Cleric (Homebrew) would no longer offer; "
                + "re-link them first");
        assertThat(replacesIdAfter(cls)).isEqualTo(globalCleric.getId());
    }

    @Test
    void clearingReplacesIsConflictWhenEntriesUseAnInheritedSubclass() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalCleric, 1);
        linkEntry(cls, lifeDomain);
        linkEntry(cls, lifeDomain);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, null);

        assertConflict(response, "2 character class entries use a subclass Cleric (Homebrew) would no longer offer; "
                + "re-link them first");
        assertThat(replacesIdAfter(cls)).isEqualTo(globalCleric.getId());
    }

    // Without a selection nothing is inherited, so such an entry is already
    // off the set; changing the replaced class still refuses to go on
    // leaving it there.
    @Test
    void clearingReplacesOnAClassWithoutASelectionStillChecksStrandedEntries() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalCleric, null);
        linkEntry(cls, lifeDomain);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, null);

        assertConflict(response, "1 character class entry uses a subclass Cleric (Homebrew) would no longer offer; "
                + "re-link them first");
    }

    // --- passing cases ---

    @Test
    void settingReplacesSucceedsWhenTheNewSetIsConsistent() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", null, 1);
        Subclass own = persistSubclass(cls, campaign.getId(), "Nox Domain");
        addSubclassFeature(own, "Night Sight", 1);
        linkEntry(cls, own);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalCleric);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replacesIdAfter(cls)).isEqualTo(globalCleric.getId());
    }

    @Test
    void changingReplacesSucceedsWhenEntriesUseOnlyOwnSubclasses() {
        CharacterClass cls = homebrew("Caster (Homebrew)", globalCleric, 2);
        Subclass own = persistSubclass(cls, campaign.getId(), "Nox Tradition");
        linkEntry(cls, own);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, globalWizard);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replacesIdAfter(cls)).isEqualTo(globalWizard.getId());
    }

    @Test
    void clearingReplacesSucceedsWhenEntriesUseOnlyOwnSubclasses() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalCleric, 1);
        Subclass own = persistSubclass(cls, campaign.getId(), "Nox Domain");
        linkEntry(cls, own);
        flushAndClear();

        ResponseEntity<?> response = setReplaces(cls, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replacesIdAfter(cls)).isNull();
    }

    // --- removing a replacing class's Subclass Selection ---

    @Test
    void removingTheSelectionOfAReplacingClassIsConflictWhenAnEntryUsesAnInheritedSubclass() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalCleric, null);
        Feature selection = addSelectionFeature(cls, "Homebrew Domain", 1);
        linkEntry(cls, lifeDomain);
        flushAndClear();

        ResponseEntity<?> response = service.removeFeature(campaign.getId(), dm.getId(), cls.getId(), selection.getId());

        assertConflict(response, "1 character class entry uses a subclass Cleric (Homebrew) would no longer offer; "
                + "re-link them first");
        flushAndClear();
        assertThat(featureRepository.findById(selection.getId())).isPresent();
    }

    @Test
    void removingTheSelectionOfAReplacingClassSucceedsWithoutStrandedEntries() {
        CharacterClass cls = homebrew("Cleric (Homebrew)", globalCleric, null);
        Feature selection = addSelectionFeature(cls, "Homebrew Domain", 1);
        flushAndClear();

        ResponseEntity<?> response = service.removeFeature(campaign.getId(), dm.getId(), cls.getId(), selection.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        flushAndClear();
        assertThat(featureRepository.findById(selection.getId())).isEmpty();
    }
}

package org.wolvitor.migrations;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.CharacterSheet.services.CasterProgressionResolver;
import org.wolvitor.CharacterSheet.services.SpellBudgetCalculator;
import org.wolvitor.CharacterSheet.services.SpellSlotCalculator;
import org.wolvitor.CharacterSheet.services.SpellbookAssembler;
import org.wolvitor.CharacterSheet.services.SpellcastingCalculator;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.Classes.services.ClassCopier;
import org.wolvitor.Classes.services.ClassManagementService;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Classes.services.SubclassService;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.Classes.ClassCopyRequestDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetRowDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetsRequestDTO;
import org.wolvitor.dtos.Classes.SubclassDTO;
import org.wolvitor.enums.CasterProgression;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Task 9 (Subclasses D5): subclass-scoped spell budgets -- a class entry
// with a linked subclass reads that subclass's (class, subclass, level) row
// when one exists, else falls back to the class's own (class, null, level)
// row (SpellbookAssembler), and the class-budget/subclass-budget replace
// routes each own only their own slice of the table.
//
// Testcontainers, real Postgres, not @DataJpaTest-over-H2 -- like
// SpellbookQueryCountTest, beside which this sits. The reason is
// subclassBudgetReplaceReplacesOnlyItsOwn's last assertion: V32's
// subclass_id FK is ON DELETE CASCADE, and the two partial unique indexes
// that replace the old single unique constraint are exactly what the
// flush-between-delete-and-saveAll pattern (both replace routes) exists to
// respect. Neither is provable against a fake datasource.
@Import({ClassManagementService.class, SubclassService.class, ClassCopier.class, FeatureTreeOperations.class,
        ActionPassiveRules.class, SubclassCatalog.class, SpellbookAssembler.class, SpellSlotCalculator.class,
        SpellBudgetCalculator.class, SpellcastingCalculator.class, CasterProgressionResolver.class,
        SpellUpcastResolver.class})
class SubclassBudgetTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ClassSpellBudgetRepository classSpellBudgetRepository;
    @Autowired
    private ClassManagementService classManagementService;
    @Autowired
    private SubclassService subclassService;
    @Autowired
    private SpellbookAssembler spellbookAssembler;

    private User dm;
    private Campaign campaign;

    @BeforeEach
    void seedCampaign() {
        dm = entityManager.persist(new User(null, "DM", "dm@subclass-budget.invalid", null, null, true, null));
        campaign = entityManager.persist(new Campaign("Subclass Budget Campaign", "code-sub-budget",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Subclass Budget Campaign", false)));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private ClassSpellBudget persistBudget(CharacterClass cls, Subclass subclass, int level, Integer cantrips) {
        ClassSpellBudget row = new ClassSpellBudget(null, cls, level, cantrips, null);
        row.setSubclass(subclass);
        return entityManager.persist(row);
    }

    private Character character(String name) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName(name);
        entityManager.persist(character);
        return character;
    }

    private void linkEntry(Character character, CharacterClass linkedClass, Subclass subclass, int level) {
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName(linkedClass.getName());
        entry.setLinkedClass(linkedClass);
        entry.setLinkedSubclass(subclass);
        entry.setLevel(level);
        entityManager.persist(entry);
    }

    // --- SpellbookAssembler's selection rule ------------------------------

    @Test
    void entryWithSubclassPrefersSubclassRow() {
        CharacterClass fighter = entityManager.persist(new CharacterClass(null, null, "Fighter", new ArrayList<>()));
        fighter.setCasterProgression(CasterProgression.THIRD);
        Subclass eldritchKnight = entityManager.persist(new Subclass(null, fighter, null, "Eldritch Knight"));
        persistBudget(fighter, null, 3, 0);
        persistBudget(fighter, eldritchKnight, 3, 2);

        Character withSubclass = character("With EK");
        linkEntry(withSubclass, fighter, eldritchKnight, 3);
        Character withoutSubclass = character("Without EK");
        linkEntry(withoutSubclass, fighter, null, 3);
        flushAndClear();

        SpellbookDTO withSubclassBook = spellbookAssembler.assemble(withSubclass, dm);
        assertThat(withSubclassBook.getClasses()).singleElement()
                .satisfies(dto -> assertThat(dto.getBudget().getMaxCantrips()).isEqualTo(2));

        SpellbookDTO withoutSubclassBook = spellbookAssembler.assemble(withoutSubclass, dm);
        assertThat(withoutSubclassBook.getClasses()).singleElement()
                .satisfies(dto -> assertThat(dto.getBudget().getMaxCantrips()).isEqualTo(0));
    }

    @Test
    void entryWithSubclassFallsBackToClassRow() {
        CharacterClass fighter = entityManager.persist(new CharacterClass(null, null, "Fighter", new ArrayList<>()));
        fighter.setCasterProgression(CasterProgression.THIRD);
        Subclass eldritchKnight = entityManager.persist(new Subclass(null, fighter, null, "Eldritch Knight"));
        // Only the class's own row exists -- no (fighter, eldritchKnight, 3) row.
        persistBudget(fighter, null, 3, 1);

        Character character = character("EK Fallback");
        linkEntry(character, fighter, eldritchKnight, 3);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(character, dm);
        assertThat(book.getClasses()).singleElement()
                .satisfies(dto -> assertThat(dto.getBudget().getMaxCantrips()).isEqualTo(1));
    }

    // --- the two replace routes --------------------------------------------

    @Test
    void classBudgetReplaceLeavesSubclassRowsAlone() {
        CharacterClass fighter = entityManager.persist(
                new CharacterClass(null, campaign.getId(), "Fighter", new ArrayList<>()));
        Subclass eldritchKnight = entityManager.persist(
                new Subclass(null, fighter, campaign.getId(), "Eldritch Knight"));
        persistBudget(fighter, null, 3, 0);
        persistBudget(fighter, eldritchKnight, 3, 2);
        flushAndClear();

        ClassSpellBudgetsRequestDTO request = new ClassSpellBudgetsRequestDTO(
                List.of(new ClassSpellBudgetRowDTO(3, 5, null)));
        ResponseEntity<?> response = classManagementService.setBudgets(campaign.getId(), dm.getId(),
                fighter.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getBudgets()).extracting(ClassSpellBudgetRowDTO::getCantripsKnown).containsExactly(5);

        flushAndClear();
        // The class's own row was replaced...
        assertThat(classSpellBudgetRepository.findByCharacterClass_IdAndSubclassIsNull(fighter.getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getCantripsKnown()).isEqualTo(5));
        // ...but the (fighter, EK, 3) row is untouched -- setBudgets must not
        // have deleted it, and the DB's partial unique index on
        // (class_id, class_level) WHERE subclass_id IS NULL must not have
        // rejected the new class row as a clash against it.
        assertThat(classSpellBudgetRepository.findBySubclass_Id(eldritchKnight.getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getCantripsKnown()).isEqualTo(2));
    }

    @Test
    void subclassBudgetReplaceReplacesOnlyItsOwn() {
        CharacterClass fighter = entityManager.persist(
                new CharacterClass(null, campaign.getId(), "Fighter", new ArrayList<>()));
        Subclass eldritchKnight = entityManager.persist(
                new Subclass(null, fighter, campaign.getId(), "Eldritch Knight"));
        Subclass champion = entityManager.persist(new Subclass(null, fighter, campaign.getId(), "Champion"));
        persistBudget(fighter, null, 3, 0);
        persistBudget(fighter, eldritchKnight, 3, 2);
        persistBudget(fighter, champion, 3, 9);
        flushAndClear();

        ClassSpellBudgetsRequestDTO request = new ClassSpellBudgetsRequestDTO(
                List.of(new ClassSpellBudgetRowDTO(3, 7, null)));
        ResponseEntity<?> response = subclassService.setBudgets(campaign.getId(), dm.getId(),
                eldritchKnight.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SubclassDTO body = (SubclassDTO) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getBudgets()).extracting(ClassSpellBudgetRowDTO::getCantripsKnown).containsExactly(7);

        flushAndClear();
        // EK's own row was replaced...
        assertThat(classSpellBudgetRepository.findBySubclass_Id(eldritchKnight.getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getCantripsKnown()).isEqualTo(7));
        // ...the class's own row is untouched...
        assertThat(classSpellBudgetRepository.findByCharacterClass_IdAndSubclassIsNull(fighter.getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getCantripsKnown()).isEqualTo(0));
        // ...and Champion's row -- a DIFFERENT subclass under the same
        // class -- is untouched too: the delete must be scoped to
        // subclass_id, not to class_id.
        assertThat(classSpellBudgetRepository.findBySubclass_Id(champion.getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getCantripsKnown()).isEqualTo(9));

        // Deleting the subclass cascades its budget row (V32:
        // class_spell_budgets.subclass_id REFERENCES subclasses(id) ON
        // DELETE CASCADE) -- proven against the real FK, not asserted by
        // reading the migration SQL. Cleared first: the persistence context
        // still holds the (now stale) cantrips=7 row from the assertions
        // above, managed and referencing eldritchKnight -- a real delete
        // request never accumulates that state (it starts a fresh
        // transaction), so this clear reproduces that, not the production
        // path.
        flushAndClear();
        ResponseEntity<?> deleteResponse = subclassService.deleteSubclass(campaign.getId(), dm.getId(),
                eldritchKnight.getId());
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        flushAndClear();
        assertThat(classSpellBudgetRepository.findBySubclass_Id(eldritchKnight.getId())).isEmpty();
    }

    // --- copyClass ---------------------------------------------------------

    @Test
    void copyClassKeepsSubclassRowsPointingAtGlobalSubclass() {
        CharacterClass globalFighter = entityManager.persist(new CharacterClass(null, null, "Fighter", new ArrayList<>()));
        Subclass eldritchKnight = entityManager.persist(new Subclass(null, globalFighter, null, "Eldritch Knight"));
        persistBudget(globalFighter, null, 3, 0);
        persistBudget(globalFighter, eldritchKnight, 3, 2);
        flushAndClear();

        ResponseEntity<?> response = classManagementService.copyClass(campaign.getId(), dm.getId(),
                globalFighter.getId(), new ClassCopyRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ClassDTO body = (ClassDTO) response.getBody();
        assertThat(body).isNotNull();
        Long copyId = body.getId();

        flushAndClear();
        List<ClassSpellBudget> copiedRows = classSpellBudgetRepository.findByCharacterClass_Id(copyId);
        assertThat(copiedRows).hasSize(2);
        // The copy's subclass-scoped row still references the GLOBAL
        // subclass -- D9's inheritance means that reference stays valid, so
        // it is carried over as-is rather than dropped or left dangling.
        assertThat(copiedRows).filteredOn(row -> row.getSubclass() != null)
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.getSubclass().getId()).isEqualTo(eldritchKnight.getId());
                    assertThat(row.getCantripsKnown()).isEqualTo(2);
                });
        assertThat(copiedRows).filteredOn(row -> row.getSubclass() == null)
                .singleElement()
                .satisfies(row -> assertThat(row.getCantripsKnown()).isEqualTo(0));
    }
}

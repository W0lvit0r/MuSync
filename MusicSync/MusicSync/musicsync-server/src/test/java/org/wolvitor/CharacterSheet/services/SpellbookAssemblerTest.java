package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.CharacterUseState;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.CharacterSheet.repos.CharacterUseStateRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.ClassSpellRow;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.GrantedSpellDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookClassDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookEntryDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The assembler is exercised against real calculators and mocked
// repositories: the calculators are the nine tasks this one integrates, and
// stubbing them would turn every assertion below into a mock echo.
@ExtendWith(MockitoExtension.class)
class SpellbookAssemblerTest {

    private static final long CHARACTER_ID = 1L;
    private static final long CAMPAIGN_ID = 9L;

    @Mock
    private CharacterClassEntryRepository classEntryRepository;
    @Mock
    private CharacterSpellRepository characterSpellRepository;
    @Mock
    private SpellListRepository spellListRepository;
    @Mock
    private CharacterClassRepository characterClassRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private ClassSpellBudgetRepository classSpellBudgetRepository;
    @Mock
    private CharacterUseStateRepository characterUseStateRepository;
    @Mock
    private CharacterFeatRepository characterFeatRepository;
    @Mock
    private InventoryItemRepository inventoryItemRepository;

    private final CasterProgressionResolver progressionResolver = new CasterProgressionResolver();

    private SpellbookAssembler assembler() {
        return new SpellbookAssembler(
                classEntryRepository,
                characterSpellRepository,
                new ClassSpellLists(spellListRepository, characterClassRepository),
                spellRepository,
                classSpellBudgetRepository,
                progressionResolver,
                new SpellSlotCalculator(progressionResolver),
                new SpellBudgetCalculator(),
                new SpellcastingCalculator(),
                new SpellUpcastResolver(),
                characterUseStateRepository,
                characterFeatRepository,
                inventoryItemRepository,
                new SheetCalculator());
    }

    // --- slots -----------------------------------------------------------

    @Test
    void aWizardFiveGetsTheFullCasterSlotsAndOneClassEntry() {
        Character character = character();
        givenClasses(classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getSlots().getSlotsByLevel()).containsExactly(4, 3, 2, 0, 0, 0, 0, 0, 0);
        assertThat(book.getSlots().getPactSlots()).isNull();
        assertThat(book.getClasses()).hasSize(1);
        assertThat(book.getClasses().get(0).getClassName()).isEqualTo("Wizard");
        assertThat(book.isCaster()).isTrue();
    }

    // D4: the class name shown is the linked class's, not the name the PDF
    // import parsed -- "Cleric" linked to "Cleric (Homebrew)" shows the latter.
    @Test
    void theClassNameIsTheLinkedClassesName() {
        Character character = character();
        Class entry = homebrewClassEntry(10L, "Cleric (Homebrew)", CasterProgression.FULL, 3, Ability.WIS);
        entry.setName("Cleric");
        givenClasses(entry);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getClasses().get(0).getClassName()).isEqualTo("Cleric (Homebrew)");
    }

    // Pact Magic is a separate pool: the warlock's five levels must not
    // raise the shared pool, which here is the wizard's two levels alone.
    @Test
    void aWarlockFiveWizardTwoKeepsPactMagicOutOfTheSharedPool() {
        Character character = character();
        givenClasses(
                classEntry(10L, "Warlock", CasterProgression.PACT, 5, Ability.CHA),
                classEntry(11L, "Wizard", CasterProgression.FULL, 2, Ability.INT));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getClasses()).hasSize(2);
        assertThat(book.getSlots().getPactSlots()).isEqualTo(2);
        assertThat(book.getSlots().getPactSlotLevel()).isEqualTo(3);
        assertThat(book.getSlots().getSlotsByLevel()[0]).isEqualTo(3);
    }

    // --- isCaster --------------------------------------------------------

    @Test
    void aFighterSixRogueFourIsNotACaster() {
        Character character = character();
        givenClasses(
                classEntry(10L, "Fighter", CasterProgression.NONE, 6, null),
                classEntry(11L, "Rogue", CasterProgression.NONE, 4, null));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.isCaster()).isFalse();
        assertThat(book.getClasses()).isEmpty();
        assertThat(book.getAvailable()).isEmpty();
        assertThat(book.getSlots().getSlotsByLevel()).containsOnly(0);
    }

    // A caster whose DM has not built a list yet is a real state, not an
    // error: the frontend renders a named empty state from exactly this
    // combination, so the two flags have to be independent.
    @Test
    void aCasterWithNoMatchingSpellListStaysACasterWithAnEmptyAvailableList() {
        Character character = character();
        givenClasses(classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.isCaster()).isTrue();
        assertThat(book.getAvailable()).isEmpty();
        assertThat(book.getClasses()).hasSize(1);
    }

    // --- available -------------------------------------------------------

    // The same spell reached through two of the character's lists is one
    // entry for that class, not two.
    @Test
    void aSpellOnTwoOfTheCharactersListsAppearsOncePerClass() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        Spell shield = spell(101L, "Shield", 1);
        // Two lists, both linked to the wizard class, both
        // carrying Fireball.
        givenListSpells(
                new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()),
                new ClassSpellRow(linkedClassIdOf(wizard), shield.getId()),
                new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()));
        givenSpells(fireball, shield);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).hasSize(2);
        assertThat(book.getAvailable()).extracting(entry -> entry.getSpell().getName())
                .containsExactly("Shield", "Fireball");
        assertThat(book.getAvailable()).allSatisfy(entry -> {
            assertThat(entry.getClassId()).isEqualTo(10L);
            assertThat(entry.getClassName()).isEqualTo("Wizard");
        });
    }

    // De-duplication is per class, never across the character: a
    // Cleric/Wizard whose DM put Command on both lists prepares it through
    // either class, so it is one entry per class entry.
    @Test
    void aSpellOnTwoClassesListsAppearsOnceForEachOfThem() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class wizard = classEntry(11L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        givenClasses(cleric, wizard);
        Spell command = spell(100L, "Command", 1);
        givenListSpells(
                new ClassSpellRow(linkedClassIdOf(cleric), command.getId()),
                new ClassSpellRow(linkedClassIdOf(wizard), command.getId()));
        givenSpells(command);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).hasSize(2);
        assertThat(book.getAvailable()).extracting(SpellbookEntryDTO::getClassId)
                .containsExactly(10L, 11L);
    }

    // A homebrew class entry reaches its lists through spell_list_classes, like a global one.
    @Test
    void aHomebrewClassEntryReadsItsListThroughItsClassLink() {
        Character character = character();
        Class runeblade = homebrewClassEntry(10L, "Runeblade", CasterProgression.HALF, 4, Ability.CHA);
        givenClasses(runeblade);
        Spell blessing = spell(100L, "Blessing", 1);
        givenListSpells(new ClassSpellRow(linkedClassIdOf(runeblade), blessing.getId()));
        givenSpells(blessing);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).hasSize(1);
        assertThat(book.getAvailable().get(0).getClassName()).isEqualTo("Runeblade");
        // No seeded budget row for a homebrew class: unknown, never zero.
        assertThat(book.getClasses().get(0).getBudget().getMaxCantrips()).isNull();
        assertThat(book.getClasses().get(0).getBudget().getMaxSpells()).isNull();
    }

    // D8: "Cleric (Homebrew)" replacing the global Cleric stands in for it
    // in its campaign, so the campaign's lists naming the global Cleric
    // reach it -- V28 moves dual-linked entries onto such a class and does
    // not copy spell-list links. A list in another campaign still does not.
    @Test
    void aReplacingHomebrewClassReachesTheListsOfTheGlobalItReplaces() {
        Character character = character();
        CharacterClass globalCleric = new CharacterClass(500L, null, "Cleric", new ArrayList<>());
        globalCleric.setSourceKey("cleric");
        Class entry = homebrewClassEntry(10L, "Cleric (Homebrew)", CasterProgression.FULL, 3, Ability.WIS);
        entry.getLinkedClass().setReplacesClass(globalCleric);
        givenClasses(entry);
        Spell bless = spell(100L, "Bless", 1);
        Spell ownSpell = spell(101L, "Sacred Flame Variant", 0);
        Spell theirs = spell(102L, "Other Campaign Spell", 1);
        long otherCampaign = CAMPAIGN_ID + 1;
        when(spellListRepository.findSpellIdsByClassIds(anyLong(), anyCollection())).thenAnswer(invocation -> {
            long campaignId = invocation.getArgument(0);
            Collection<Long> classIds = invocation.getArgument(1);
            List<ClassSpellRow> rows = new ArrayList<>();
            if (campaignId == CAMPAIGN_ID && classIds.contains(500L)) {
                rows.add(new ClassSpellRow(500L, bless.getId()));
            }
            if (campaignId == CAMPAIGN_ID && classIds.contains(linkedClassIdOf(entry))) {
                rows.add(new ClassSpellRow(linkedClassIdOf(entry), ownSpell.getId()));
            }
            if (campaignId == otherCampaign && classIds.contains(500L)) {
                rows.add(new ClassSpellRow(500L, theirs.getId()));
            }
            return rows;
        });
        givenSpells(bless, ownSpell, theirs);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).extracting(e -> e.getSpell().getName())
                .containsExactlyInAnyOrder("Bless", "Sacred Flame Variant");
        assertThat(book.getAvailable()).allSatisfy(e -> assertThat(e.getClassId()).isEqualTo(10L));
        verify(spellListRepository).findSpellIdsByClassIds(eq(CAMPAIGN_ID),
                argThat((Collection<Long> ids) -> ids.containsAll(List.of(500L, linkedClassIdOf(entry))) && ids.size() == 2));
    }

    // A spell list in another campaign that happens to reference the same
    // global class is not this character's list.
    @Test
    void theListLookupIsScopedToTheCharactersCampaign() {
        Character character = character();
        givenClasses(classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT));

        assembler().assemble(character, null);

        ArgumentCaptor<Long> campaignId = ArgumentCaptor.forClass(Long.class);
        verify(spellListRepository).findSpellIdsByClassIds(campaignId.capture(), anyCollection());
        assertThat(campaignId.getValue()).isEqualTo(CAMPAIGN_ID);
    }

    // B3a S2: the seeded standard list reaches the spellbook with no DM list
    // at all in the campaign.
    @Test
    void availableIncludesSeededClassSpellsWithoutAnyDmList() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireBolt = spell(100L, "Fire Bolt", 0);
        when(spellListRepository.findSeededSpellIdsByClassIds(anyCollection()))
                .thenReturn(List.of(new ClassSpellRow(linkedClassIdOf(wizard), fireBolt.getId())));
        givenSpells(fireBolt);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).extracting(entry -> entry.getSpell().getName())
                .containsExactly("Fire Bolt");
        assertThat(book.getAvailable().get(0).isUnlisted()).isFalse();
    }

    // P1: Eldritch Knight (a Fighter subclass that casts) is offered the
    // spells of the class it names, not its parent class's (none).
    @Test
    void subclassCasterIsOfferedItsListClassSpells() {
        Character character = character();
        Class fighter = classEntry(10L, "Fighter", CasterProgression.NONE, 5, null);
        CharacterClass wizardClass = new CharacterClass(300L, null, "Wizard", new ArrayList<>());
        Subclass knight = new Subclass(70L, fighter.getLinkedClass(), null, "Eldritch Knight");
        knight.setCasterProgression(CasterProgression.THIRD);
        knight.setSpellcastingAbility(Ability.INT);
        knight.setSpellListClass(wizardClass);
        fighter.setLinkedSubclass(knight);
        givenClasses(fighter);
        Spell fireBolt = spell(100L, "Fire Bolt", 0);
        when(spellListRepository.findSeededSpellIdsByClassIds(anyCollection()))
                .thenReturn(List.of(new ClassSpellRow(wizardClass.getId(), fireBolt.getId())));
        givenSpells(fireBolt);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).extracting(entry -> entry.getSpell().getName())
                .containsExactly("Fire Bolt");
        assertThat(book.getAvailable().get(0).getClassName()).isEqualTo("Fighter");
    }

    // An available entry the character has already prepared through that
    // same class is flagged, so the picker can render it as checked without
    // a second round trip.
    @Test
    void anAvailableEntryIsFlaggedWhenItIsAlreadyPreparedThroughThatClass() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        Spell shield = spell(101L, "Shield", 1);
        givenListSpells(
                new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()),
                new ClassSpellRow(linkedClassIdOf(wizard), shield.getId()));
        givenSpells(fireball, shield);
        givenCharacterSpells(preparedSpell(1L, character, fireball, wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).filteredOn(entry -> entry.getSpell().getId().equals(100L))
                .singleElement()
                .satisfies(entry -> assertThat(entry.isPrepared()).isTrue());
        assertThat(book.getAvailable()).filteredOn(entry -> entry.getSpell().getId().equals(101L))
                .singleElement()
                .satisfies(entry -> assertThat(entry.isPrepared()).isFalse());
    }

    // A prepared row whose class link is null -- what the back-fill leaves
    // for a multiclass character -- must still show its spell as prepared.
    // Left unflagged, the player sees it unchecked, prepares it again, and
    // the widened unique constraint happily gives them a SECOND row for one
    // spell, quietly spending two of their prepared slots on it.
    @Test
    void anAvailableEntryIsFlaggedWhenThePreparedRowHasNoClassLink() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        Spell shield = spell(101L, "Shield", 1);
        givenListSpells(
                new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()),
                new ClassSpellRow(linkedClassIdOf(wizard), shield.getId()));
        givenSpells(fireball, shield);
        givenCharacterSpells(preparedSpell(1L, character, fireball, null));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).filteredOn(entry -> entry.getSpell().getId().equals(100L))
                .singleElement()
                .satisfies(entry -> assertThat(entry.isPrepared()).isTrue());
        assertThat(book.getAvailable()).filteredOn(entry -> entry.getSpell().getId().equals(101L))
                .singleElement()
                .satisfies(entry -> assertThat(entry.isPrepared()).isFalse());
    }

    // --- available: unlisted bucket --------------------------------------

    // A spell reached only through a reachable spell list is list-backed:
    // the ordinary case, asserted here so the two cases below have a
    // baseline to contrast against.
    @Test
    void aSpellOnAReachableListIsMarkedListBacked() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        givenListSpells(new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()));
        givenSpells(fireball);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).singleElement()
                .satisfies(entry -> assertThat(entry.isUnlisted()).isFalse());
    }

    // A spell the character has a prepared row for, that no reachable
    // spell list contains -- an import, a DM grant, a list the DM later
    // deleted -- must still surface on the available side, in its own
    // bucket, rather than being reachable only while prepared.
    @Test
    void aSpellTheCharacterHasARowForAndNoListContainsAppearsOnceMarkedUnlisted() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell grantedSpell = spell(200L, "Otherworldly Whisper", 2);
        givenCharacterSpells(preparedSpell(1L, character, grantedSpell, wizard));
        // No spell list carries this spell at all.

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).singleElement().satisfies(entry -> {
            assertThat(entry.getSpell().getName()).isEqualTo("Otherworldly Whisper");
            assertThat(entry.getClassId()).isEqualTo(10L);
            assertThat(entry.isUnlisted()).isTrue();
            assertThat(entry.isPrepared()).isTrue();
        });
    }

    // The bug this task exists to prevent: appending the character's own
    // rows to the list-backed entries without de-duplication produces a
    // SECOND entry for a spell that happens to be both on a reachable list
    // and on the character's own row. It must appear once, and marked
    // list-backed -- the list is the entry's primary source, and the
    // (class entry, spell) key the list-backed pass already used is what
    // must suppress the second, unlisted copy.
    @Test
    void aSpellOnBothARowAndAReachableListAppearsOnceMarkedListBacked() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        givenListSpells(new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()));
        givenSpells(fireball);
        givenCharacterSpells(preparedSpell(1L, character, fireball, wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getAvailable()).singleElement().satisfies(entry -> {
            assertThat(entry.getSpell().getId()).isEqualTo(100L);
            assertThat(entry.isUnlisted()).isFalse();
            assertThat(entry.isPrepared()).isTrue();
        });
    }

    // The whole point of this task: a spell that reached the sheet off-list
    // and was later UNPREPARED (prepared=false, row not deleted -- see
    // CharacterSpellController) must still surface in the unlisted bucket.
    // Sourcing the bucket from prepared rows only would make this row
    // invisible everywhere: not in `prepared` (correctly, it isn't
    // prepared) and not in `available` either (the bug), leaving it
    // permanently unreachable even though the row still exists.
    @Test
    void anUnpreparedOffListSpellStillAppearsInTheUnlistedBucket() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell forgottenGrant = spell(300L, "Forgotten Grant", 2);
        givenCharacterSpells(unpreparedSpell(1L, character, forgottenGrant, wizard));
        // No spell list carries this spell at all.

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getPrepared()).isEmpty();
        assertThat(book.getAvailable()).singleElement().satisfies(entry -> {
            assertThat(entry.getSpell().getName()).isEqualTo("Forgotten Grant");
            assertThat(entry.isUnlisted()).isTrue();
            assertThat(entry.isPrepared()).isFalse();
        });
    }

    // --- prepared --------------------------------------------------------

    @Test
    void aPreparedSpellCarriesTheClassItWasPreparedThroughAndThatClassesValues() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class wizard = classEntry(11L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        givenClasses(cleric, wizard);
        Spell bless = spell(100L, "Bless", 1);
        givenCharacterSpells(preparedSpell(1L, character, bless, wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.getClassId()).isEqualTo(11L);
            assertThat(entry.getClassName()).isEqualTo("Wizard");
            assertThat(entry.isPrepared()).isTrue();
            assertThat(entry.getSpell().getName()).isEqualTo("Bless");
        });
        // WIS 16 (+3) and INT 18 (+4) with a proficiency bonus of 2: the two
        // classes must not share one DC.
        SpellbookClassDTO clericEntry = classNamed(book, "Cleric");
        SpellbookClassDTO wizardEntry = classNamed(book, "Wizard");
        assertThat(clericEntry.getSpellcasting().getSaveDC()).isEqualTo(13);
        assertThat(wizardEntry.getSpellcasting().getSaveDC()).isEqualTo(14);
        assertThat(clericEntry.getSpellcasting().isCalculated()).isTrue();
        assertThat(clericEntry.getSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(wizardEntry.getSpellcastingAbility()).isEqualTo(Ability.INT);
    }

    // A natively created class has no SpellClass row: the ability, the DC and
    // the prepared budget all come from the class and the derived sheet.
    @Test
    void aNativeClassWithoutSpellClassRowsReportsItsAbilityDcAndBudget() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, null);
        cleric.getLinkedClass().setSpellcastingAbility(Ability.WIS);
        givenClasses(cleric);

        SpellbookClassDTO dto = assembler().assemble(character, null).getClasses().get(0);

        assertThat(dto.getSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(dto.getSpellcasting().getSaveDC()).isEqualTo(13);   // 8 + 2 + 3
        assertThat(dto.getSpellcasting().isCalculated()).isTrue();
        assertThat(dto.getBudget().getMaxSpells()).isEqualTo(6);       // WIS +3 + level 3
    }

    // The counter under each class is that class's own, never the
    // character's total.
    @Test
    void preparedCountsAreCountedPerClassEntryNotAcrossTheCharacter() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class wizard = classEntry(11L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        givenClasses(cleric, wizard);
        givenCharacterSpells(
                preparedSpell(1L, character, spell(100L, "Bless", 1), cleric),
                preparedSpell(2L, character, spell(101L, "Command", 1), cleric),
                preparedSpell(3L, character, spell(102L, "Shield", 1), wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(classNamed(book, "Cleric").getPreparedSpells()).isEqualTo(2);
        assertThat(classNamed(book, "Wizard").getPreparedSpells()).isEqualTo(1);
        assertThat(book.getPrepared()).hasSize(3);
    }

    // Now that the repository read behind this assembler returns EVERY row
    // (prepared or not) rather than only prepared ones, `prepared` must
    // still list only the prepared rows -- a leaked unprepared row here
    // would show the player a spell as prepared when it is not.
    @Test
    void anUnpreparedRowIsNeverListedInPrepared() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        givenCharacterSpells(
                preparedSpell(1L, character, spell(100L, "Fireball", 3), wizard),
                unpreparedSpell(2L, character, spell(101L, "Shield", 1), wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getPrepared()).singleElement()
                .satisfies(entry -> assertThat(entry.getSpell().getName()).isEqualTo("Fireball"));
    }

    // The most dangerous regression this widened read could cause: an
    // inflated prepared count silently tells the player they have fewer
    // slots remaining than they actually do. One prepared and one
    // unprepared row on the SAME class must count as one, not two.
    @Test
    void countPreparedIgnoresUnpreparedRowsOnTheSameClass() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        givenCharacterSpells(
                preparedSpell(1L, character, spell(100L, "Fireball", 3), wizard),
                unpreparedSpell(2L, character, spell(101L, "Shield", 1), wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(classNamed(book, "Wizard").getPreparedSpells()).isEqualTo(1);
    }

    // Cantrips count against their own budget, so they are counted apart
    // from levelled spells -- and, again, per class.
    @Test
    void cantripsAreCountedApartFromLevelledSpellsAndPerClass() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class wizard = classEntry(11L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        givenClasses(cleric, wizard);
        givenCharacterSpells(
                preparedSpell(1L, character, spell(100L, "Sacred Flame", 0), cleric),
                preparedSpell(2L, character, spell(101L, "Guidance", 0), cleric),
                preparedSpell(3L, character, spell(102L, "Fire Bolt", 0), wizard),
                preparedSpell(4L, character, spell(103L, "Shield", 1), wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(classNamed(book, "Cleric").getPreparedCantrips()).isEqualTo(2);
        assertThat(classNamed(book, "Cleric").getPreparedSpells()).isZero();
        assertThat(classNamed(book, "Wizard").getPreparedCantrips()).isEqualTo(1);
        assertThat(classNamed(book, "Wizard").getPreparedSpells()).isEqualTo(1);
    }

    // A row that predates the class link renders with no class and no DC
    // rather than being dropped from the character's own spellbook.
    @Test
    void aPreparedRowWithNoClassLinkIsStillListed() {
        Character character = character();
        givenClasses(classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT));
        givenCharacterSpells(preparedSpell(1L, character, spell(100L, "Bless", 1), null));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.getClassId()).isNull();
            assertThat(entry.getClassName()).isNull();
        });
        assertThat(classNamed(book, "Wizard").getPreparedSpells()).isZero();
    }

    // --- budgets ---------------------------------------------------------

    @Test
    void eachClassReadsItsOwnSeededBudgetRow() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class bard = classEntry(11L, "Bard", CasterProgression.FULL, 2, Ability.CHA);
        givenClasses(cleric, bard);
        givenBudgets(
                budgetRow(linkedClassIdOf(cleric), 3, 3, null),
                budgetRow(linkedClassIdOf(bard), 2, 2, 5));

        SpellbookDTO book = assembler().assemble(character, null);

        // Cleric prepares WIS(+3) + level 3 = 6, and is labelled "Prepared".
        assertThat(classNamed(book, "Cleric").getBudget().getMaxCantrips()).isEqualTo(3);
        assertThat(classNamed(book, "Cleric").getBudget().getMaxSpells()).isEqualTo(6);
        assertThat(classNamed(book, "Cleric").getBudget().isPrepared()).isTrue();
        // Bard reads spellsKnown straight from the table, and is "Known".
        assertThat(classNamed(book, "Bard").getBudget().getMaxCantrips()).isEqualTo(2);
        assertThat(classNamed(book, "Bard").getBudget().getMaxSpells()).isEqualTo(5);
        assertThat(classNamed(book, "Bard").getBudget().isPrepared()).isFalse();
    }

    // The budget rows of the whole character are read in one call keyed by
    // (class, level) -- one query per class is exactly the N+1
    // this read must not have.
    @Test
    void budgetRowsAreReadForEveryClassInOneCall() {
        Character character = character();
        givenClasses(
                classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS),
                classEntry(11L, "Bard", CasterProgression.FULL, 2, Ability.CHA));

        assembler().assemble(character, null);

        verify(classSpellBudgetRepository).findByCharacterClass_IdInAndClassLevelIn(
                anyCollection(), anyCollection());
    }

    // A budget row for the right class at the WRONG level must not be read
    // as that class's budget: the bulk lookup asks for every (class,
    // level) the character has, and the database answers the cross product.
    @Test
    void aBudgetRowAtAnotherClassesLevelIsNotUsed() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class bard = classEntry(11L, "Bard", CasterProgression.FULL, 2, Ability.CHA);
        givenClasses(cleric, bard);
        givenBudgets(
                budgetRow(linkedClassIdOf(cleric), 3, 3, null),
                budgetRow(linkedClassIdOf(cleric), 2, 99, null),   // cleric at the bard's level
                budgetRow(linkedClassIdOf(bard), 2, 2, 5),
                budgetRow(linkedClassIdOf(bard), 3, 98, 98));      // bard at the cleric's level

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(classNamed(book, "Cleric").getBudget().getMaxCantrips()).isEqualTo(3);
        assertThat(classNamed(book, "Bard").getBudget().getMaxCantrips()).isEqualTo(2);
    }

    // --- resolved values -------------------------------------------------

    // A cantrip's dice scale with CHARACTER level, not with the level of the
    // class it was prepared through -- and SpellDTO carries only the base
    // dice, so the resolved block is the only place the sheet can read them.
    @Test
    void aCantripResolvesAtTheCharactersTotalLevel() {
        Character character = character();
        Class cleric = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Class wizard = classEntry(11L, "Wizard", CasterProgression.FULL, 2, Ability.INT);
        givenClasses(cleric, wizard);
        Spell fireBolt = spell(100L, "Fire Bolt", 0);
        fireBolt.getUpcastRows().add(upcastRow(fireBolt, 5, 2));
        fireBolt.getUpcastRows().add(upcastRow(fireBolt, 11, 3));
        givenCharacterSpells(preparedSpell(1L, character, fireBolt, wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        // Cleric 3 + Wizard 2 is character level 5: the level-5 row applies,
        // the level-11 one does not.
        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.getCastLevel()).isEqualTo(5);
            assertThat(entry.getResolved().getDieAmount()).isEqualTo(2);
            assertThat(entry.getResolved().getDieType()).isEqualTo(DamageDie.D10);
        });
    }

    // A levelled spell carries no resolved block at all: at its own level
    // no upcast row applies, so it would only restate the spell's own
    // damages, once per class the spell is reachable through.
    @Test
    void aLevelledSpellSitsAtItsOwnLevelWithNoResolvedBlock() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        withBaseDamage(fireball, 8, DamageDie.D6);
        fireball.getUpcastRows().add(upcastRow(fireball, 4, 9));
        givenCharacterSpells(preparedSpell(1L, character, fireball, wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.getCastLevel()).isEqualTo(3);
            assertThat(entry.getResolved()).isNull();
            // The spell's own dice travel with it as they always did.
            assertThat(entry.getSpell().getDamages()).hasSize(1);
            assertThat(entry.getSpell().getDamages().get(0).getAmount()).isEqualTo(8);
        });
    }

    // --- trail (spells-views D1) ----------------------------------------

    // character() is owned by OWNER_ID; the campaign's DM is DM.
    private static final long OWNER_ID = 3L;
    private static final User DM = new User(77L, "Dungeon Mistress", "dm@example.invalid", null, null, true, null, null);

    @Test
    void aRowTheDmLastChangedIsMarkedAndNamedInPrepared() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Instant at = Instant.parse("2026-09-21T18:30:00Z");
        givenCharacterSpells(changedBy(preparedSpell(1L, character, spell(100L, "Fireball", 3), wizard),
                DM.getId(), at));

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.isChangedByNonOwner()).isTrue();
            assertThat(entry.getChangedByName()).isEqualTo("Dungeon Mistress");
            assertThat(entry.getChangedAt()).isEqualTo(at);
        });
    }

    // The owner's own edits are the normal case, and flagging them would
    // bury the exception: no trail at all.
    @Test
    void aRowTheOwnerLastChangedCarriesNoTrail() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        givenCharacterSpells(changedBy(preparedSpell(1L, character, spell(100L, "Fireball", 3), wizard),
                OWNER_ID, Instant.now()));

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.isChangedByNonOwner()).isFalse();
            assertThat(entry.getChangedByName()).isNull();
            assertThat(entry.getChangedAt()).isNull();
        });
    }

    // lastModifiedBy null = nobody changed the row since the column existed.
    @Test
    void aRowNobodyHasChangedCarriesNoTrail() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        givenCharacterSpells(preparedSpell(1L, character, spell(100L, "Fireball", 3), wizard));

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getPrepared()).singleElement()
                .satisfies(entry -> assertThat(entry.isChangedByNonOwner()).isFalse());
    }

    // An editor who is neither the owner nor the CURRENT DM -- e.g. a DM
    // who has since handed the campaign over. Still flagged; no name, and
    // no placeholder standing in for one.
    @Test
    void aRowChangedBySomeoneWhoIsNotTheCurrentDmIsMarkedWithNoName() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Instant at = Instant.parse("2026-09-20T10:00:00Z");
        givenCharacterSpells(changedBy(preparedSpell(1L, character, spell(100L, "Fireball", 3), wizard),
                555L, at));

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getPrepared()).singleElement().satisfies(entry -> {
            assertThat(entry.isChangedByNonOwner()).isTrue();
            assertThat(entry.getChangedByName()).isNull();
            assertThat(entry.getChangedAt()).isEqualTo(at);
        });
    }

    // The case the trail exists for: the DM UNPREPARES a list-backed spell.
    // It leaves `prepared`, so the list-backed available entry is the only
    // place left that can say who did it.
    @Test
    void aListBackedSpellTheDmUnpreparedCarriesTheTrailInAvailable() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        givenListSpells(new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()));
        givenSpells(fireball);
        givenCharacterSpells(changedBy(unpreparedSpell(1L, character, fireball, wizard), DM.getId(), Instant.now()));

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getPrepared()).isEmpty();
        assertThat(book.getAvailable()).singleElement().satisfies(entry -> {
            assertThat(entry.isUnlisted()).isFalse();
            assertThat(entry.isPrepared()).isFalse();
            assertThat(entry.isChangedByNonOwner()).isTrue();
            assertThat(entry.getChangedByName()).isEqualTo("Dungeon Mistress");
        });
    }

    // Unlisted entries come from the row itself, so they carry its trail.
    @Test
    void anUnlistedSpellTheDmChangedCarriesTheTrail() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        givenCharacterSpells(changedBy(unpreparedSpell(1L, character, spell(300L, "Forgotten Grant", 2), wizard),
                DM.getId(), Instant.now()));

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getAvailable()).singleElement().satisfies(entry -> {
            assertThat(entry.isUnlisted()).isTrue();
            assertThat(entry.isChangedByNonOwner()).isTrue();
            assertThat(entry.getChangedByName()).isEqualTo("Dungeon Mistress");
        });
    }

    // A list-backed spell the character has no row for has no trail.
    @Test
    void aListBackedSpellWithNoRowCarriesNoTrail() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 5, Ability.INT);
        givenClasses(wizard);
        Spell fireball = spell(100L, "Fireball", 3);
        givenListSpells(new ClassSpellRow(linkedClassIdOf(wizard), fireball.getId()));
        givenSpells(fireball);

        SpellbookDTO book = assembler().assemble(character, DM);

        assertThat(book.getAvailable()).singleElement()
                .satisfies(entry -> assertThat(entry.isChangedByNonOwner()).isFalse());
    }

    // --- granted: picked options (character creation B8) -------------------

    // A subclass option's spell carries the subclass name as its source, as
    // the subclass's granted features do; the unpicked option grants nothing.
    @Test
    void pickedOptionGrantsItsSpells() {
        Character character = character();
        Class entry = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Subclass life = new Subclass(70L, entry.getLinkedClass(), null, "Life Domain");
        Feature blessing = new Feature(71L, null, 3, "d", null, null, new ArrayList<>(), new ArrayList<>());
        blessing.setName("Blessing");
        blessing.setKind(FeatureKind.CHOICE);
        blessing.setSelectionType(SelectionType.OPTIONS);
        blessing.getPickCounts().add(new FeaturePickCount(null, blessing, 3, 1));
        Feature dawn = spellOption(blessing, 72L, "Dawn", 720L, spell(1L, "Light", 0));
        spellOption(blessing, 73L, "Dusk", 730L, spell(2L, "Darkness", 2));
        life.getFeatures().add(blessing);
        entry.setLinkedSubclass(life);
        givenClasses(entry);
        character.getPicks().add(CharacterPick.option(character, blessing, dawn));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getSpellName()).isEqualTo("Light");
            assertThat(row.getSpellEffectId()).isEqualTo(720L);
            assertThat(row.getFeatureId()).isEqualTo(72L);
            assertThat(row.getFeatureName()).isEqualTo("Dawn");
            assertThat(row.getSourceName()).isEqualTo("Life Domain");
        });
    }

    // --- granted: feats (character creation B2b F4) --------------------------

    // A feat with one Selection whose picked option always prepares `spell`.
    private static CharacterFeat spellFeatRow(long id, String name, Spell spell) {
        Feat feat = new Feat(id, null, name);
        Feature selection = new Feature(id + 1, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        selection.setName("Spell");
        selection.setKind(FeatureKind.CHOICE);
        selection.setSelectionType(SelectionType.OPTIONS);
        selection.getPickCounts().add(new FeaturePickCount(null, selection, 1, 1));
        selection.setFeat(feat);
        feat.getFeatures().add(selection);
        Feature option = spellOption(selection, id + 2, spell.getName(), id + 3, spell);
        CharacterFeat row = new CharacterFeat(id + 4, null, name, feat, 0);
        row.getPicks().add(CharacterFeatPick.option(row, selection, option));
        return row;
    }

    // A feat grants its spells only while the FEAT choice it fills is open; a
    // feat that is not attached to a choice always does.
    @Test
    void aFeatOnAClosedChoiceGrantsNoSpells() {
        Character character = character();
        givenClasses();
        CharacterFeat fromThePdf = spellFeatRow(300L, "Fey Touched", spell(1L, "Misty Step", 2));
        CharacterFeat onAClosedChoice = spellFeatRow(400L, "Shadow Touched", spell(2L, "Invisibility", 2));
        // No class of the character has this choice.
        Feature featChoice = new Feature(500L, null, 4, "d", null, null, new ArrayList<>(), new ArrayList<>());
        featChoice.setKind(FeatureKind.CHOICE);
        featChoice.setSelectionType(SelectionType.FEAT);
        onAClosedChoice.setChoiceFeature(featChoice);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID))
                .thenReturn(List.of(fromThePdf, onAClosedChoice));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getSpellName, GrantedSpellDTO::getSourceName)
                .containsExactly(tuple("Misty Step", "Fey Touched"));
    }

    // --- granted: picked spells (character creation B3a) ---------------------

    @Test
    void pickedSpeciesCantripIsGranted() {
        Character character = character();
        givenClasses();
        Feature cantrip = spellChoice(801L, "Cantrip", 1, 1, 0);
        character.setLinkedSpecies(species("High Elf", cantrip));
        Spell fireBolt = spell(1L, "Fire Bolt", 0);
        character.getPicks().add(spellPick(900L, character, cantrip, fireBolt));
        givenSpells(fireBolt);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getSpellId()).isEqualTo(1L);
            assertThat(row.getSpellName()).isEqualTo("Fire Bolt");
            assertThat(row.getSpellLevel()).isZero();
            assertThat(row.getSourceName()).isEqualTo("High Elf");
            assertThat(row.getFeatureName()).isEqualTo("Cantrip");
            assertThat(row.getFeatureId()).isEqualTo(801L);
            assertThat(row.getAccessType()).isEqualTo(SpellAccessType.PERMANENT);
            assertThat(row.isAtWill()).isFalse();
            assertThat(row.getCharacterPickId()).isEqualTo(900L);
            assertThat(row.getCharacterFeatPickId()).isNull();
            assertThat(row.getSpellEffectId()).isNull();
            assertThat(row.getCharacterFeatId()).isNull();
            assertThat(row.getUseCost()).isEqualTo(1);
            assertThat(row.getMaxUses()).isNull();
            assertThat(row.getRegainAt()).isNull();
            assertThat(row.getUsed()).isNull();
        });
    }

    // The choice is reached at class level 5; the entry is level 3.
    @Test
    void pickedSpellOfAClosedChoiceIsNot() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        Feature later = spellChoice(801L, "Later Spell", 5, 1, 1);
        wizard.getLinkedClass().getFeatures().add(later);
        givenClasses(wizard);
        Spell shield = spell(1L, "Shield", 1);
        character.getPicks().add(spellPick(900L, character, later, shield));
        givenSpells(shield);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).isEmpty();
    }

    // One pick allowed, three stored (one of them twice the same spell): the
    // first distinct one in pick order counts.
    @Test
    void surplusPickedSpellsAreIgnored() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        Feature choice = spellChoice(801L, "Bonus Spells", 1, 2, 1);
        wizard.getLinkedClass().getFeatures().add(choice);
        givenClasses(wizard);
        Spell shield = spell(1L, "Shield", 1);
        Spell sleep = spell(2L, "Sleep", 1);
        Spell alarm = spell(3L, "Alarm", 1);
        // Added out of id order on purpose.
        character.getPicks().add(spellPick(903L, character, choice, alarm));
        character.getPicks().add(spellPick(901L, character, choice, shield));
        character.getPicks().add(spellPick(900L, character, choice, shield));
        character.getPicks().add(spellPick(902L, character, choice, sleep));
        givenSpells(shield, sleep, alarm);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getSpellName, GrantedSpellDTO::getCharacterPickId)
                .containsExactly(tuple("Shield", 900L), tuple("Sleep", 902L));
    }

    // Pact of the Tome: its cantrips count only while the Tome option is
    // picked. The row names the top-level feature and carries the nested choice.
    @Test
    void nestedSpellPicksNeedTheirOption() {
        Character character = character();
        Class warlock = classEntry(10L, "Warlock", CasterProgression.PACT, 3, Ability.CHA);
        Feature boon = new Feature(810L, null, 3, "d", null, null, new ArrayList<>(), new ArrayList<>());
        boon.setName("Pact Boon");
        boon.setKind(FeatureKind.CHOICE);
        boon.setSelectionType(SelectionType.OPTIONS);
        boon.getPickCounts().add(new FeaturePickCount(null, boon, 3, 1));
        Feature tome = option(boon, 811L, "Pact of the Tome");
        option(boon, 812L, "Pact of the Blade");
        Feature cantrips = spellChoice(813L, "Cantrips", 3, 3, 0);
        cantrips.setParentFeature(tome);
        tome.getOptions().add(cantrips);
        warlock.getLinkedClass().getFeatures().add(boon);
        givenClasses(warlock);
        Spell guidance = spell(1L, "Guidance", 0);
        character.getPicks().add(spellPick(900L, character, cantrips, guidance));
        givenSpells(guidance);

        assertThat(assembler().assemble(character, null).getGranted()).isEmpty();

        character.getPicks().add(optionPick(901L, character, boon, tome));

        assertThat(assembler().assemble(character, null).getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getSpellName()).isEqualTo("Guidance");
            assertThat(row.getFeatureName()).isEqualTo("Pact Boon");
            assertThat(row.getFeatureId()).isEqualTo(813L);
            assertThat(row.getSourceName()).isEqualTo("Warlock");
            assertThat(row.getCharacterPickId()).isEqualTo(900L);
        });
    }

    // Mystic Arcanum: once per long rest, counted on the pick.
    @Test
    void limitedPickHasItsOwnCounter() {
        Character character = character();
        Class warlock = classEntry(10L, "Warlock", CasterProgression.PACT, 11, Ability.CHA);
        Feature arcanum = limitedSpellChoice(801L, "Mystic Arcanum", 11, 1, 6, 1, RegainAt.LONG_REST);
        warlock.getLinkedClass().getFeatures().add(arcanum);
        givenClasses(warlock);
        Spell eyebite = spell(1L, "Eyebite", 6);
        CharacterPick pick = spellPick(900L, character, arcanum, eyebite);
        character.getPicks().add(pick);
        givenSpells(eyebite);
        givenUseStates(pickUseState(character, pick, 1));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAccessType()).isEqualTo(SpellAccessType.LIMITED);
            assertThat(row.isAtWill()).isFalse();
            assertThat(row.getMaxUses()).isEqualTo(1);
            assertThat(row.getRegainAt()).isEqualTo(RegainAt.LONG_REST);
            assertThat(row.getUsed()).isEqualTo(1);
            assertThat(row.getCharacterPickId()).isEqualTo(900L);
        });
    }

    // Signature Spells: each picked spell once per short rest, on its own.
    @Test
    void twoLimitedPicksOfOneChoiceCountSeparately() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 20, Ability.INT);
        Feature signature = limitedSpellChoice(801L, "Signature Spells", 20, 2, 3, 1, RegainAt.SHORT_REST);
        wizard.getLinkedClass().getFeatures().add(signature);
        givenClasses(wizard);
        Spell fireball = spell(1L, "Fireball", 3);
        Spell counterspell = spell(2L, "Counterspell", 3);
        CharacterPick spent = spellPick(900L, character, signature, fireball);
        character.getPicks().add(spent);
        character.getPicks().add(spellPick(901L, character, signature, counterspell));
        givenSpells(fireball, counterspell);
        givenUseStates(pickUseState(character, spent, 1));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted())
                .extracting(GrantedSpellDTO::getSpellName, GrantedSpellDTO::getCharacterPickId,
                        GrantedSpellDTO::getMaxUses, GrantedSpellDTO::getUsed)
                .containsExactly(tuple("Counterspell", 901L, 1, null), tuple("Fireball", 900L, 1, 1));
    }

    @Test
    void atWillPickIsFlagged() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 18, Ability.INT);
        Feature mastery = spellChoice(801L, "Spell Mastery", 18, 1, 1);
        mastery.setSpellAccess(SpellChoiceAccess.AT_WILL);
        wizard.getLinkedClass().getFeatures().add(mastery);
        givenClasses(wizard);
        Spell shield = spell(1L, "Shield", 1);
        character.getPicks().add(spellPick(900L, character, mastery, shield));
        givenSpells(shield);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAccessType()).isEqualTo(SpellAccessType.PERMANENT);
            assertThat(row.isAtWill()).isTrue();
            assertThat(row.getMaxUses()).isNull();
            assertThat(row.getUsed()).isNull();
        });
    }

    // Magic Initiate: the picked class option opens its spell choices.
    @Test
    void featSpellPicksAreGranted() {
        Character character = character();
        givenClasses();
        Spell light = spell(1L, "Light", 0);
        Spell bless = spell(2L, "Bless", 1);
        MagicInitiate feat = magicInitiate(character);
        feat.row.getPicks().add(featOptionPick(950L, feat.row, feat.spellList, feat.cleric));
        CharacterFeatPick cantripPick = featSpellPick(951L, feat.row, feat.cantrips, light);
        CharacterFeatPick spellPick = featSpellPick(952L, feat.row, feat.firstLevel, bless);
        feat.row.getPicks().add(cantripPick);
        feat.row.getPicks().add(spellPick);
        // One cantrip allowed: the second pick is surplus.
        feat.row.getPicks().add(featSpellPick(953L, feat.row, feat.cantrips, spell(3L, "Mending", 0)));
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(feat.row));
        givenUseStates(featPickUseState(character, spellPick, 1));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getSpellName).containsExactly("Bless", "Light");
        assertThat(book.getGranted()).allSatisfy(row -> {
            assertThat(row.getSourceName()).isEqualTo("Magic Initiate");
            assertThat(row.getFeatureName()).isEqualTo("Spell List");
            assertThat(row.getCharacterFeatId()).isEqualTo(feat.row.getId());
            assertThat(row.getCharacterPickId()).isNull();
            assertThat(row.getSpellEffectId()).isNull();
        });
        GrantedSpellDTO blessRow = book.getGranted().get(0);
        assertThat(blessRow.getCharacterFeatPickId()).isEqualTo(952L);
        assertThat(blessRow.getFeatureId()).isEqualTo(feat.firstLevel.getId());
        assertThat(blessRow.getAccessType()).isEqualTo(SpellAccessType.LIMITED);
        assertThat(blessRow.getMaxUses()).isEqualTo(1);
        assertThat(blessRow.getRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(blessRow.getUsed()).isEqualTo(1);
        GrantedSpellDTO lightRow = book.getGranted().get(1);
        assertThat(lightRow.getCharacterFeatPickId()).isEqualTo(951L);
        assertThat(lightRow.getFeatureId()).isEqualTo(feat.cantrips.getId());
        assertThat(lightRow.getAccessType()).isEqualTo(SpellAccessType.PERMANENT);
        assertThat(lightRow.getUsed()).isNull();
    }

    @Test
    void featSpellUnderAnUnpickedOptionIsNot() {
        Character character = character();
        givenClasses();
        MagicInitiate feat = magicInitiate(character);
        feat.row.getPicks().add(featSpellPick(951L, feat.row, feat.cantrips, spell(1L, "Light", 0)));
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(feat.row));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).isEmpty();
    }

    // The feat fills a FEAT choice no class of the character has.
    @Test
    void inactiveFeatGrantsNothing() {
        Character character = character();
        givenClasses();
        MagicInitiate feat = magicInitiate(character);
        feat.row.getPicks().add(featOptionPick(950L, feat.row, feat.spellList, feat.cleric));
        feat.row.getPicks().add(featSpellPick(951L, feat.row, feat.cantrips, spell(1L, "Light", 0)));
        Feature featChoice = new Feature(500L, null, 4, "d", null, null, new ArrayList<>(), new ArrayList<>());
        featChoice.setKind(FeatureKind.CHOICE);
        featChoice.setSelectionType(SelectionType.FEAT);
        feat.row.setChoiceFeature(featChoice);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(feat.row));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).isEmpty();
    }

    // Two entries linking one class walk the same choice: a pick is granted once.
    @Test
    void pickIsGrantedOnceWhenTwoEntriesLinkOneClass() {
        Character character = character();
        Class first = classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        Class second = baseClassEntry(11L, "Wizard", 2, Ability.INT);
        second.setLinkedClass(first.getLinkedClass());
        Feature choice = spellChoice(801L, "Bonus Spells", 1, 1, 0);
        first.getLinkedClass().getFeatures().add(choice);
        givenClasses(first, second);
        Spell light = spell(1L, "Light", 0);
        character.getPicks().add(spellPick(900L, character, choice, light));
        givenSpells(light);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getCharacterPickId).containsExactly(900L);
    }

    // The second entry must not let a surplus pick through in place of the granted one.
    @Test
    void secondEntryOfOneClassGrantsNoSurplusPick() {
        Character character = character();
        Class first = classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        Class second = baseClassEntry(11L, "Wizard", 2, Ability.INT);
        second.setLinkedClass(first.getLinkedClass());
        Feature choice = spellChoice(801L, "Bonus Spells", 1, 1, 0);
        first.getLinkedClass().getFeatures().add(choice);
        givenClasses(first, second);
        Spell light = spell(1L, "Light", 0);
        Spell mending = spell(2L, "Mending", 0);
        character.getPicks().add(spellPick(900L, character, choice, light));
        character.getPicks().add(spellPick(901L, character, choice, mending));
        givenSpells(light, mending);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getCharacterPickId).containsExactly(900L);
    }

    // Owner ruling: a picked spell is no prepared row and uses no budget.
    @Test
    void pickedSpellsDoNotCountAgainstTheBudget() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        Feature choice = spellChoice(801L, "Bonus Spells", 1, 2, 0);
        wizard.getLinkedClass().getFeatures().add(choice);
        givenClasses(wizard);
        Spell light = spell(1L, "Light", 0);
        Spell mending = spell(2L, "Mending", 0);
        character.getPicks().add(spellPick(900L, character, choice, light));
        character.getPicks().add(spellPick(901L, character, choice, mending));
        givenSpells(light, mending);
        givenCharacterSpells(
                preparedSpell(1L, character, spell(100L, "Fire Bolt", 0), wizard),
                preparedSpell(2L, character, spell(101L, "Shield", 1), wizard));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).hasSize(2);
        assertThat(classNamed(book, "Wizard").getPreparedCantrips()).isEqualTo(1);
        assertThat(classNamed(book, "Wizard").getPreparedSpells()).isEqualTo(1);
        assertThat(book.getPrepared()).extracting(entry -> entry.getSpell().getName())
                .containsExactly("Fire Bolt", "Shield");
    }

    // INT 18 (+4), proficiency bonus 2 -- the class entry's own numbers.
    @Test
    void castingNumbersForAClassSource() {
        Character character = character();
        Class wizard = classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT);
        Feature choice = spellChoice(801L, "Bonus Spells", 1, 1, 0);
        wizard.getLinkedClass().getFeatures().add(choice);
        givenClasses(wizard);
        Spell light = spell(1L, "Light", 0);
        character.getPicks().add(spellPick(900L, character, choice, light));
        givenSpells(light);

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAbility()).isEqualTo(Ability.INT);
            assertThat(row.getSaveDc()).isEqualTo(14);        // 8 + 2 + 4
            assertThat(row.getAttackBonus()).isEqualTo(6);    // 2 + 4
        });
        assertThat(classNamed(book, "Wizard").getSpellcasting().getSaveDC()).isEqualTo(14);
    }

    // The ability the species link chose (CHA 14, +2); nothing when it chose none.
    @Test
    void castingNumbersForASpeciesSource() {
        Character character = character();
        givenClasses();
        Feature cantrip = spellChoice(801L, "Cantrip", 1, 1, 0);
        character.setLinkedSpecies(species("High Elf", cantrip));
        Spell fireBolt = spell(1L, "Fire Bolt", 0);
        character.getPicks().add(spellPick(900L, character, cantrip, fireBolt));
        givenSpells(fireBolt);

        assertThat(assembler().assemble(character, null).getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAbility()).isNull();
            assertThat(row.getSaveDc()).isNull();
            assertThat(row.getAttackBonus()).isNull();
        });

        character.setSpeciesSpellcastingAbility(Ability.CHA);

        assertThat(assembler().assemble(character, null).getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAbility()).isEqualTo(Ability.CHA);
            assertThat(row.getSaveDc()).isEqualTo(12);        // 8 + 2 + 2
            assertThat(row.getAttackBonus()).isEqualTo(4);    // 2 + 2
        });
    }

    // The feat row's pick on its active spellcasting-ability choice (WIS 16, +3).
    @Test
    void castingNumbersForAFeatSource() {
        Character character = character();
        givenClasses();
        MagicInitiate feat = magicInitiate(character);
        feat.row.getPicks().add(featOptionPick(950L, feat.row, feat.spellList, feat.cleric));
        feat.row.getPicks().add(featSpellPick(951L, feat.row, feat.cantrips, spell(1L, "Light", 0)));
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(feat.row));

        assertThat(assembler().assemble(character, null).getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAbility()).isNull();
            assertThat(row.getSaveDc()).isNull();
            assertThat(row.getAttackBonus()).isNull();
        });

        CharacterFeatPick abilityPick = CharacterFeatPick.ability(feat.row, feat.ability, Ability.WIS);
        abilityPick.setId(954L);
        feat.row.getPicks().add(abilityPick);

        assertThat(assembler().assemble(character, null).getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getAbility()).isEqualTo(Ability.WIS);
            assertThat(row.getSaveDc()).isEqualTo(13);        // 8 + 2 + 3
            assertThat(row.getAttackBonus()).isEqualTo(5);    // 2 + 3
        });
    }

    // A SpellEffect row of a subclass feature casts with its class entry's numbers.
    @Test
    void effectBasedGrantsGetCastingNumbersToo() {
        Character character = character();
        Class entry = classEntry(10L, "Cleric", CasterProgression.FULL, 3, Ability.WIS);
        Subclass life = new Subclass(70L, entry.getLinkedClass(), null, "Life Domain");
        Feature blessing = new Feature(71L, null, 3, "d", null, null, new ArrayList<>(), new ArrayList<>());
        blessing.setName("Blessing");
        blessing.setKind(FeatureKind.CHOICE);
        blessing.setSelectionType(SelectionType.OPTIONS);
        blessing.getPickCounts().add(new FeaturePickCount(null, blessing, 3, 1));
        Feature dawn = spellOption(blessing, 72L, "Dawn", 720L, spell(1L, "Light", 0));
        life.getFeatures().add(blessing);
        entry.setLinkedSubclass(life);
        givenClasses(entry);
        character.getPicks().add(CharacterPick.option(character, blessing, dawn));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getSpellEffectId()).isEqualTo(720L);
            assertThat(row.getCharacterPickId()).isNull();
            assertThat(row.isAtWill()).isFalse();
            assertThat(row.getAbility()).isEqualTo(Ability.WIS);
            assertThat(row.getSaveDc()).isEqualTo(13);        // 8 + 2 + 3
            assertThat(row.getAttackBonus()).isEqualTo(5);
        });
    }

    // An item defines no spellcasting ability of its own.
    @Test
    void itemGrantsHaveNone() {
        Character character = character();
        givenClasses(classEntry(10L, "Wizard", CasterProgression.FULL, 3, Ability.INT));
        CatalogItem ring = new CatalogItem(60L, "Ring of Sparks", "d", null, null, 1.0);
        Passive passive = new Passive(null, null, "Sparks", "d", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        SpellEffect effect = new SpellEffect();
        effect.setId(600L);
        effect.setPassive(passive);
        effect.setSpell(spell(1L, "Spark Bolt", 0));
        effect.setAccessType(SpellAccessType.PERMANENT);
        passive.getSpellEffects().add(effect);
        ring.getPassives().add(passive);
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(new InventoryItem(61L, CAMPAIGN_ID, 3L, ring, 1)));

        SpellbookDTO book = assembler().assemble(character, null);

        assertThat(book.getGranted()).singleElement().satisfies(row -> {
            assertThat(row.getSourceName()).isEqualTo("Ring of Sparks");
            assertThat(row.getAbility()).isNull();
            assertThat(row.getSaveDc()).isNull();
            assertThat(row.getAttackBonus()).isNull();
        });
    }

    // A SPELLS choice reached at `level` with `picks` picks of `spellLevel`.
    private static Feature spellChoice(long id, String name, int level, int picks, int spellLevel) {
        Feature choice = new Feature(id, null, level, "d", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setName(name);
        choice.setKind(FeatureKind.CHOICE);
        choice.setSelectionType(SelectionType.SPELLS);
        choice.setSpellLevel(spellLevel);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, level, picks));
        return choice;
    }

    private static Feature limitedSpellChoice(long id, String name, int level, int picks, int spellLevel, int uses,
                                              RegainAt regainAt) {
        Feature choice = spellChoice(id, name, level, picks, spellLevel);
        choice.setSpellAccess(SpellChoiceAccess.LIMITED);
        choice.setSpellUses(uses);
        choice.setSpellRegainAt(regainAt);
        return choice;
    }

    private static Feature option(Feature selection, long id, String name) {
        Feature option = new Feature(id, null, selection.getLevel(), "d", null, null, new ArrayList<>(),
                new ArrayList<>());
        option.setName(name);
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(selection);
        selection.getOptions().add(option);
        return option;
    }

    private static Species species(String name, Feature... features) {
        Species species = new Species(40L, null, null, name);
        species.getFeatures().addAll(List.of(features));
        return species;
    }

    private static CharacterPick spellPick(long id, Character character, Feature selection, Spell spell) {
        CharacterPick pick = CharacterPick.spell(character, selection, spell);
        pick.setId(id);
        return pick;
    }

    private static CharacterPick optionPick(long id, Character character, Feature selection, Feature option) {
        CharacterPick pick = CharacterPick.option(character, selection, option);
        pick.setId(id);
        return pick;
    }

    private static CharacterFeatPick featSpellPick(long id, CharacterFeat row, Feature selection, Spell spell) {
        CharacterFeatPick pick = CharacterFeatPick.spell(row, selection, spell);
        pick.setId(id);
        return pick;
    }

    private static CharacterFeatPick featOptionPick(long id, CharacterFeat row, Feature selection, Feature option) {
        CharacterFeatPick pick = CharacterFeatPick.option(row, selection, option);
        pick.setId(id);
        return pick;
    }

    private static CharacterUseState pickUseState(Character character, CharacterPick pick, int used) {
        CharacterUseState state = new CharacterUseState(null, character, null, null, null, used);
        state.setCharacterPick(pick);
        return state;
    }

    private static CharacterUseState featPickUseState(Character character, CharacterFeatPick pick, int used) {
        CharacterUseState state = new CharacterUseState(null, character, null, null, null, used);
        state.setCharacterFeatPick(pick);
        return state;
    }

    private void givenUseStates(CharacterUseState... rows) {
        when(characterUseStateRepository.findByCharacter_Id(CHARACTER_ID)).thenReturn(List.of(rows));
    }

    // Magic Initiate as seeded: "Spell List" (one class option) whose option
    // nests one cantrip (always), one 1st-level spell (once per long rest) and
    // the spellcasting ability.
    private record MagicInitiate(CharacterFeat row, Feature spellList, Feature cleric, Feature cantrips,
                                 Feature firstLevel, Feature ability) {
    }

    private static MagicInitiate magicInitiate(Character character) {
        Feat feat = new Feat(700L, null, "Magic Initiate");
        Feature spellList = new Feature(701L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        spellList.setName("Spell List");
        spellList.setKind(FeatureKind.CHOICE);
        spellList.setSelectionType(SelectionType.OPTIONS);
        spellList.getPickCounts().add(new FeaturePickCount(null, spellList, 1, 1));
        spellList.setFeat(feat);
        feat.getFeatures().add(spellList);
        Feature cleric = option(spellList, 702L, "Cleric");
        Feature cantrips = spellChoice(703L, "Cantrip", 1, 1, 0);
        Feature firstLevel = limitedSpellChoice(704L, "1st-level Spell", 1, 1, 1, 1, RegainAt.LONG_REST);
        Feature ability = new Feature(705L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        ability.setName("Spellcasting Ability");
        ability.setKind(FeatureKind.CHOICE);
        ability.setSelectionType(SelectionType.ABILITY);
        ability.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        ability.getSelectionAbilities().add(Ability.WIS);
        ability.getPickCounts().add(new FeaturePickCount(null, ability, 1, 1));
        for (Feature nested : List.of(cantrips, firstLevel, ability)) {
            nested.setParentFeature(cleric);
            cleric.getOptions().add(nested);
        }
        return new MagicInitiate(new CharacterFeat(706L, character, "Magic Initiate", feat, 0), spellList, cleric,
                cantrips, firstLevel, ability);
    }

    // An OPTION under `selection` whose one passive always prepares `spell`.
    private static Feature spellOption(Feature selection, long id, String name, long effectId, Spell spell) {
        Feature option = new Feature(id, null, selection.getLevel(), "d", null, null, new ArrayList<>(),
                new ArrayList<>());
        option.setName(name);
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(selection);
        selection.getOptions().add(option);
        Passive passive = new Passive(null, option, name, "d", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        SpellEffect effect = new SpellEffect();
        effect.setId(effectId);
        effect.setPassive(passive);
        effect.setSpell(spell);
        effect.setAccessType(SpellAccessType.ALWAYS_PREPARED);
        passive.getSpellEffects().add(effect);
        option.getPassives().add(passive);
        return option;
    }

    private static CharacterSpell changedBy(CharacterSpell row, long userId, Instant at) {
        row.setLastModifiedBy(userId);
        row.setLastModifiedAt(at);
        return row;
    }

    // --- fixtures --------------------------------------------------------

    private static Character character() {
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(3L);
        character.setIntelligence(18);   // +4
        character.setWisdom(16);         // +3
        character.setCharisma(14);       // +2
        character.setProficiencyBonus(2);
        return character;
    }

    // An entry linked to a global class (source key = lower-cased name, as
    // GlobalClassSeeder seeds it).
    private static Class classEntry(long id, String name, CasterProgression progression, int level, Ability ability) {
        CharacterClass global = new CharacterClass(100 + id, null, name, new ArrayList<>());
        global.setSourceKey(name.toLowerCase());
        global.setCasterProgression(progression);
        Class entry = baseClassEntry(id, name, level, ability);
        entry.setLinkedClass(global);
        return entry;
    }

    private static Class homebrewClassEntry(long id, String name, CasterProgression progression, int level,
                                            Ability ability) {
        CharacterClass campaignClass = new CharacterClass(200 + id, CAMPAIGN_ID, name, new ArrayList<>());
        campaignClass.setCasterProgression(progression);
        Class entry = baseClassEntry(id, name, level, ability);
        entry.setLinkedClass(campaignClass);
        return entry;
    }

    private static Class baseClassEntry(long id, String name, int level, Ability ability) {
        Class entry = new Class();
        entry.setId(id);
        entry.setName(name);
        entry.setLevel(level);
        if (ability != null) {
            SpellClass spellcasting = new SpellClass();
            spellcasting.setSpellcastingAbility(ability);
            entry.getSpellcasting().add(spellcasting);
        }
        return entry;
    }

    private static Long linkedClassIdOf(Class entry) {
        return entry.getLinkedClass().getId();
    }

    private static Spell spell(long id, String name, int level) {
        Spell spell = new Spell();
        spell.setId(id);
        spell.setName(name);
        spell.setLevel(level);
        return spell;
    }

    private static void withBaseDamage(Spell spell, int amount, DamageDie die) {
        Damage damage = new Damage();
        damage.setSpell(spell);
        damage.setAmount(amount);
        damage.setDie(die);
        damage.setDamageType(DamageTypes.FIRE);
        spell.getDamages().add(damage);
    }

    private static SpellUpcastRow upcastRow(Spell spell, int level, int dieAmount) {
        SpellUpcastRow row = new SpellUpcastRow();
        row.setSpell(spell);
        row.setLevel(level);
        row.setDieAmount(dieAmount);
        row.setDieType(DamageDie.D10);
        return row;
    }

    private static CharacterSpell preparedSpell(long id, Character character, Spell spell, Class classEntry) {
        CharacterSpell prepared = new CharacterSpell(id, character, spell, true, true);
        prepared.setCharacterClass(classEntry);
        return prepared;
    }

    // A row that exists but is NOT currently prepared -- what PATCH
    // .../spells/{id} with prepared=false leaves behind; it never deletes
    // the row (see CharacterSpellController). This is the row the unlisted
    // bucket exists to keep reachable: off-list and unprepared, it must not
    // vanish from both `prepared` (correctly) and `available` (the bug).
    private static CharacterSpell unpreparedSpell(long id, Character character, Spell spell, Class classEntry) {
        CharacterSpell row = new CharacterSpell(id, character, spell, false, true);
        row.setCharacterClass(classEntry);
        return row;
    }

    private static ClassSpellBudget budgetRow(Long classId, int level, Integer cantrips, Integer spells) {
        CharacterClass characterClass = new CharacterClass();
        characterClass.setId(classId);
        ClassSpellBudget row = new ClassSpellBudget();
        row.setCharacterClass(characterClass);
        row.setClassLevel(level);
        row.setCantripsKnown(cantrips);
        row.setSpellsKnown(spells);
        return row;
    }

    private static SpellbookClassDTO classNamed(SpellbookDTO book, String name) {
        return book.getClasses().stream()
                .filter(entry -> name.equals(entry.getClassName()))
                .findFirst()
                .orElseThrow();
    }

    // --- stubbing --------------------------------------------------------

    private void givenClasses(Class... entries) {
        when(classEntryRepository.findEntriesWithSpellcasting(CHARACTER_ID)).thenReturn(List.of(entries));
    }

    // Stubs the repository's fetch-joined read of EVERY one of the
    // character's rows -- prepared or not. SpellbookAssembler is the one
    // that filters to prepared=true where that is what's wanted; this
    // fixture hands back exactly what a real query would, so a test using
    // only preparedSpell(...) rows still exercises the same filtering path
    // as one that mixes in unpreparedSpell(...) rows.
    private void givenCharacterSpells(CharacterSpell... rows) {
        when(characterSpellRepository.findByCharacterIdWithSpells(CHARACTER_ID)).thenReturn(List.of(rows));
    }

    private void givenListSpells(ClassSpellRow... rows) {
        when(spellListRepository.findSpellIdsByClassIds(eq(CAMPAIGN_ID), anyCollection()))
                .thenReturn(List.of(rows));
    }

    private void givenBudgets(ClassSpellBudget... rows) {
        when(classSpellBudgetRepository.findByCharacterClass_IdInAndClassLevelIn(anyCollection(), anyCollection()))
                .thenReturn(List.of(rows));
    }

    // Answers with exactly the spells that were asked for, so an assembler
    // that asks for the wrong ids gets nothing back rather than a fixture
    // that happens to contain what it needed.
    private void givenSpells(Spell... spells) {
        Map<Long, Spell> byId = new HashMap<>();
        for (Spell spell : spells) {
            byId.put(spell.getId(), spell);
        }
        when(spellRepository.findAllById(any())).thenAnswer(invocation -> {
            Collection<Long> requested = invocation.getArgument(0);
            List<Spell> found = new ArrayList<>();
            requested.forEach(id -> found.add(byId.get(id)));
            found.removeIf(Objects::isNull);
            return found;
        });
    }
}

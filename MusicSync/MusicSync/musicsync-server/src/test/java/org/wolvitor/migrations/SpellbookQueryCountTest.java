package org.wolvitor.migrations;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.services.CasterProgressionResolver;
import org.wolvitor.CharacterSheet.services.SpellBudgetCalculator;
import org.wolvitor.CharacterSheet.services.SpellSlotCalculator;
import org.wolvitor.CharacterSheet.services.SpellbookAssembler;
import org.wolvitor.CharacterSheet.services.SpellbookService;
import org.wolvitor.CharacterSheet.services.SpellcastingCalculator;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookEntryDTO;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellSchool;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

// The spellbook is one aggregate read of a character's whole Spells tab:
// class entries, their spell_classes rows, the campaign's matching spell
// lists, every spell on them with its damages and upcast rows, and the
// character's prepared rows. Its statement count must grow with NEITHER the
// number of spells NOR the number of classes -- the conditions epic already
// had to fix exactly this shape of N+1 once.
//
// Mirrors InventoryListQueryCountTest, which is the in-house precedent.
@Import({SpellbookService.class, CharacterInventoryService.class, SpellbookAssembler.class,
        SpellSlotCalculator.class, SpellBudgetCalculator.class, SpellcastingCalculator.class, CasterProgressionResolver.class, SpellUpcastResolver.class, org.wolvitor.CharacterSheet.derived.SheetCalculator.class, org.wolvitor.Spells.services.ClassSpellLists.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class SpellbookQueryCountTest extends PostgresMigrationTestBase {

    // A little above today's count; one query per spell would blow through
    // this at 30 spells regardless. Derived-sheet-values task 9: the
    // assembler now derives the sheet once per request (SheetCalculator walks
    // the character's classes, subclasses, species and feat features,
    // passives and the effect lists -- lazy collections, constant in number).
    // Measured in an isolated run: 32 statements for EVERY fixture
    // (5 and 30 spells, one and two classes), up from 19; equality across
    // the variants still holds, which is the property this test guards.
    // Character creation B1: 33 for every fixture -- the sheet derivation
    // loads the character's picks (Character.picks, one statement, also for
    // a character without picks); the granted-spells walk reuses them.
    // 33 + 4 headroom.
    private static final long MAX_STATEMENTS = 37;

    // Editor ids that match no user: far above anything the container's
    // identity sequence will hand out in this test class.
    private static final long NOBODY_ID_BASE = 9_000_000L;
    private long nobodyIds;

    @Autowired
    private SpellbookService spellbookService;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private record Fixture(Long campaignId, Long ownerId, String dmName, Long characterId, int classes,
                           int spellsPerList) {
    }

    // The payload scales with the fixture; the statement count must not.
    @Test
    void theSpellbookTakesTheSameNumberOfStatementsFor5And30Spells() {
        Fixture small = seed("small", 1, 5);
        Fixture large = seed("large", 1, 30);

        long forSmall = statementsFor(() -> spellbookOf(small));
        long forLarge = statementsFor(() -> spellbookOf(large));

        assertThat(forLarge).isEqualTo(forSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    // The one that catches a per-class spell-list lookup: a second casting
    // class brings a second spell list, and an IN-clause lookup costs the
    // same for both where a lookup per class does not.
    //
    // Measured on the Flyway-migrated PostgreSQL container: 11 statements
    // for every one of the four fixtures above and below (10 before
    // spells-views D1; the +1 is SpellbookService's campaign lookup through
    // CharacterInventoryService.findCharacter, which brings the DM with it
    // on the same statement -- constant, not per entry). Still 11 after the
    // class-model merge: the one spell-list query replaced the global-class
    // one (the homebrew-class query was already skipped here, since no
    // fixture entry had a campaign class), and fetch-joining the linked
    // class's replacesClass costs no statement -- the two-class fixture's
    // second entry is a homebrew class replacing a global (its list names
    // the global), and still measures 11. This equality can
    // really fail -- rewriting SpellbookAssembler's global-class lookup as
    // one query per class moved the two-class fixture up by one
    // and failed exactly this assertion; resolving the trail's editor name
    // with a per-entry userRepository.findById moved small/large from 11/11
    // to 14/26 (the unmatched "grant" editors, see seed) and failed both.
    //
    // 12 for both single and multi as of I5: every fixture's first class
    // entry (and, in the two-class fixture, its second too) now links a
    // subclass, adding subclassBudgetRows' one findBySubclass_IdInAnd-
    // ClassLevelIn statement -- ONE per call regardless of how many
    // subclass-linked entries feed its IN-clause, so single and multi both
    // simply moved from 11 to 12 together. Proven to actually guard the
    // regression it exists for: temporarily dropping
    // findEntriesWithSpellcasting's `left join fetch entry.linkedSubclass`
    // moved multi to 13 while single stayed at 12 (CasterProgressionResolver
    // .resolve's linkedSubclass.getCasterProgression() read lazy-loads once
    // per subclass-linked entry, and multi has two where single has one) and
    // failed exactly this assertion.
    //
    // 19 for every fixture as of E2 task 4: `granted`'s walk adds five
    // CONSTANT statements regardless of fixture shape --
    // characterUseStateRepository.findByCharacter_Id (the use-state map,
    // once), one SUBSELECT for every loaded class's linkedClass.features,
    // one for every loaded linkedSubclass.features, characterFeatRepository
    // .findWithFeatByCharacterId (empty here) and inventoryItemRepository
    // .findByCharacterIdOrderByIdAsc (empty here) -- moving every fixture
    // from 12 to 17, PLUS two more from the granted-spell-bearing feature
    // seed() now adds to the first entry (feature.passives and
    // passive.spellEffects, which only fire once real Feature rows exist to
    // walk), landing on 19. Added to i == 0 only, so it costs the SAME one
    // statement in the two-class fixture as in the one-class fixture, and
    // small/large (same classCount, different spellsPerList) are untouched
    // by it entirely -- both equalities below still hold, now at 19/19.
    @Test
    void theSpellbookTakesTheSameNumberOfStatementsForOneAndTwoClasses() {
        Fixture oneClass = seed("one-class", 1, 5);
        Fixture twoClasses = seed("two-classes", 2, 5);

        long single = statementsFor(() -> spellbookOf(oneClass));
        long multi = statementsFor(() -> spellbookOf(twoClasses));

        assertThat(single).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(multi).isEqualTo(single);
    }

    // B3a Task 7: what every fixture above measures, pinned. Picked spells are
    // read off rows the read already loads (the character's picks, the feat
    // rows' picks, the one use-state query), so a character without spell
    // picks pays nothing for them: this is the count measured before picked
    // spells reached the spellbook (33 as described above, plus the seeded
    // class lists' statement of B3a Task 3).
    private static final long STATEMENTS_WITHOUT_SPELL_PICKS = 34;

    @Test
    void aCharacterWithoutSpellPicksCostsNoExtraStatement() {
        Fixture plain = seed("no-picks", 1, 5);

        assertThat(statementsFor(() -> spellbookOf(plain))).isEqualTo(STATEMENTS_WITHOUT_SPELL_PICKS);
    }

    // The picked spells themselves cost one statement however many there are.
    @Test
    void spellPicksCostTheSameForOneAndThreePicks() {
        Fixture one = seed("one-pick", 1, 5);
        addSpellPicks(one, 1);
        Fixture three = seed("three-picks", 1, 5);
        addSpellPicks(three, 3);

        long forOne = statementsFor(() -> grantedOf(one, 1));
        long forThree = statementsFor(() -> grantedOf(three, 3));

        assertThat(forThree).isEqualTo(forOne).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    // A SPELLS choice on the fixture's first class with `count` picked cantrips.
    private void addSpellPicks(Fixture fixture, int count) {
        // seed() leaves the character managed with an empty classes list.
        entityManager.clear();
        Character character = entityManager.find(Character.class, fixture.characterId());
        CharacterClass linked = character.getClasses().get(0).getLinkedClass();
        Feature choice = new Feature(null, linked, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setName("Picked Cantrips");
        choice.setKind(FeatureKind.CHOICE);
        choice.setSelectionType(SelectionType.SPELLS);
        choice.setSpellLevel(0);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, count));
        entityManager.persist(choice);
        for (int i = 0; i < count; i++) {
            entityManager.persist(CharacterPick.spell(character, choice,
                    spell(fixture.campaignId(), "Picked Cantrip " + fixture.characterId() + " " + i, 0)));
        }
        entityManager.flush();
    }

    // The fixture's one effect-based row plus its picked cantrips.
    private int grantedOf(Fixture fixture, int picks) {
        SpellbookDTO book = spellbook(fixture);
        assertThat(book.getGranted()).hasSize(1 + picks);
        assertThat(book.getGranted()).filteredOn(row -> row.getCharacterPickId() != null)
                .hasSize(picks)
                .allSatisfy(row -> {
                    assertThat(row.getSpellName()).startsWith("Picked Cantrip ");
                    assertThat(row.getFeatureName()).isEqualTo("Picked Cantrips");
                    assertThat(row.getSaveDc()).isNotNull();
                });
        return book.getGranted().size();
    }

    // Global classes are shared: two campaigns' DMs both build a list for
    // the same "Wizard", and one character must not see the other
    // campaign's spells. Behavioural, against the real schema, because the
    // only thing standing between these two lists is the campaignId filter
    // in the JPQL -- a filter no argument-capturing test can prove is
    // applied, and one that a semantic weakening (`or list.campaignId is
    // null`) would leave passing everywhere else.
    @Test
    void aSpellListInAnotherCampaignIsNotThisCharactersSpellList() {
        CharacterClass shared = new CharacterClass(null, null, "Shared Wizard", new ArrayList<>());
        shared.setCasterProgression(CasterProgression.FULL);
        entityManager.persist(shared);
        ClassSpellBudget budget = new ClassSpellBudget();
        budget.setCharacterClass(shared);
        budget.setClassLevel(5);
        budget.setCantripsKnown(3);
        entityManager.persist(budget);

        Fixture mine = seed("mine", 1, 5, shared);
        seed("theirs", 1, 5, shared);

        SpellbookDTO book = spellbook(mine);

        // 5 list-backed spells, plus the fixture's own two prepared rows
        // (Cantrip/Levelled "mine") and its three off-list "grant" rows,
        // all of which sit on no list at all and so surface in the
        // unlisted bucket -- see spellbookOf.
        assertThat(book.getAvailable()).hasSize(10);
        assertThat(book.getAvailable())
                .extracting(entry -> entry.getSpell().getName())
                .allSatisfy(name -> assertThat(name).contains("mine"))
                .noneMatch(name -> name.contains("theirs"));
    }

    // The measured call really maps what it loaded: the assertions below
    // walk every association the read is supposed to have fetched, so a
    // regression that stopped loading one of them fails here rather than
    // silently lowering the count.
    private int spellbookOf(Fixture fixture) {
        SpellbookDTO book = spellbook(fixture);
        assertThat(book.isCaster()).isTrue();
        assertThat(book.getClasses()).hasSize(fixture.classes());
        assertThat(book.getClasses()).allSatisfy(entry -> {
            assertThat(entry.getSpellcasting().getSaveDC()).isNotNull();
            assertThat(entry.getBudget().getMaxCantrips()).isNotNull();
        });
        // One entry per (class, spell), so two classes with a list each see
        // their own list only -- plus the fixture's own two prepared rows
        // (a cantrip and a levelled spell, both on entries.get(0) and on NO
        // list at all), which surface once each as the unlisted bucket,
        // constant regardless of classCount or spellsPerList since they are
        // seeded once per fixture.
        //
        // Plus, in the unlisted bucket, the off-list rows unprepared by
        // editors who match no user (see seed): one per DM row.
        int dmRowsPerList = (fixture.spellsPerList() + 1) / 2;
        int dmRows = fixture.classes() * dmRowsPerList;
        assertThat(book.getAvailable()).hasSize(fixture.classes() * fixture.spellsPerList() + 2 + dmRows);
        assertThat(book.getAvailable()).allSatisfy(entry ->
                assertThat(entry.getSpell().getDamages()).hasSize(1));
        assertThat(book.getAvailable()).filteredOn(entry -> entry.isUnlisted() && !entry.isChangedByNonOwner())
                .hasSize(2)
                .allSatisfy(entry -> assertThat(entry.isPrepared()).isTrue())
                .extracting(entry -> entry.getSpell().getName())
                .allSatisfy(name -> assertThat(name).containsAnyOf("Cantrip ", "Levelled "));
        // Changed by someone who is not the character's owner, and not the
        // DM either: marked, timestamped, and NOT named -- no placeholder.
        assertThat(book.getAvailable()).filteredOn(entry -> entry.isUnlisted() && entry.isChangedByNonOwner())
                .hasSize(dmRows)
                .allSatisfy(entry -> {
                    assertThat(entry.isPrepared()).isFalse();
                    assertThat(entry.getChangedByName()).isNull();
                    assertThat(entry.getChangedAt()).isNotNull();
                    assertThat(entry.getSpell().getName()).contains(" grant ");
                });
        // The cantrip on each list, plus the fixture's own unlisted
        // cantrip, is the one entry that carries a resolved block, and
        // reading it is what proves the upcast rows were loaded.
        assertThat(book.getAvailable())
                .filteredOn(entry -> entry.getSpell().getLevel() == 0)
                .hasSize(fixture.classes() + 1)
                .allSatisfy(entry -> {
                    assertThat(entry.getResolved().getDieType()).isNotNull();
                    assertThat(entry.getCastLevel()).isNotZero();
                });
        assertThat(book.getAvailable())
                .filteredOn(entry -> entry.getSpell().getLevel() > 0)
                .allSatisfy(entry -> assertThat(entry.getResolved()).isNull());
        // The levelled spell's upcast row at level 4 must not apply at its
        // own level 3 -- which also proves the rows were loaded.
        // Prepared: the fixture's own two, plus every list spell the DM
        // prepared (the even-indexed ones, see seed). The first class counts
        // its own list's cantrip (index 0, so always DM-prepared) and its
        // DM-prepared levelled spells on top of the fixture's one of each.
        assertThat(book.getPrepared()).hasSize(2 + dmRows);
        assertThat(book.getClasses().get(0).getPreparedCantrips()).isEqualTo(1 + 1);
        assertThat(book.getClasses().get(0).getPreparedSpells()).isEqualTo(1 + dmRowsPerList - 1);
        // The trail really ran: every DM-changed row is marked and NAMED in
        // `prepared` and on its list-backed `available` entry, and the
        // fixture's own never-changed rows are not marked. Without this,
        // a regression that skipped name resolution would lower the count
        // rather than fail.
        assertThat(book.getPrepared()).filteredOn(SpellbookEntryDTO::isChangedByNonOwner)
                .hasSize(dmRows)
                .allSatisfy(entry -> {
                    assertThat(entry.getChangedByName()).isEqualTo(fixture.dmName());
                    assertThat(entry.getChangedAt()).isNotNull();
                });
        assertThat(book.getPrepared()).filteredOn(entry -> !entry.isChangedByNonOwner())
                .hasSize(2)
                .allSatisfy(entry -> assertThat(entry.getChangedByName()).isNull());
        assertThat(book.getAvailable())
                .filteredOn(entry -> !entry.isUnlisted() && entry.isChangedByNonOwner())
                .hasSize(dmRows)
                .allSatisfy(entry -> {
                    assertThat(entry.isPrepared()).isTrue();
                    assertThat(entry.getChangedByName()).isEqualTo(fixture.dmName());
                });
        assertThat(book.getAvailable())
                .filteredOn(entry -> !entry.isUnlisted() && !entry.isChangedByNonOwner())
                .hasSize(fixture.classes() * fixture.spellsPerList() - dmRows)
                .allSatisfy(entry -> assertThat(entry.isPrepared()).isFalse());
        // E2 task 4: the one GRANTED class feature seed() adds to the first
        // entry surfaces as exactly one `granted` row, constant regardless of
        // classCount or spellsPerList -- proving the walk's three extra
        // SUBSELECTs (linkedClass.features / feature.passives /
        // passive.spellEffects) actually return the row rather than merely
        // firing empty. It never appears in `prepared`/`available`: it is on
        // no SpellList and has no CharacterSpell row of its own.
        assertThat(book.getGranted()).hasSize(1);
        assertThat(book.getGranted().get(0).getSpellName()).startsWith("Granted Spell ");
        assertThat(book.getGranted().get(0).getFeatureName()).startsWith("Granted Feature ");
        assertThat(book.getGranted().get(0).getAccessType()).isEqualTo(SpellAccessType.ALWAYS_PREPARED);
        return book.getAvailable().size();
    }

    private SpellbookDTO spellbook(Fixture fixture) {
        ResponseEntity<?> response = spellbookService.getSpellbook(
                fixture.campaignId(), fixture.characterId(), fixture.ownerId());
        SpellbookDTO book = (SpellbookDTO) response.getBody();
        assertThat(book).isNotNull();
        return book;
    }

    private long statementsFor(Supplier<Integer> call) {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        call.get();
        long statements = statistics.getPrepareStatementCount();
        entityManager.clear();
        return statements;
    }

    // --- fixture ---------------------------------------------------------

    private Fixture seed(String name, int classCount, int spellsPerList) {
        return seed(name, classCount, spellsPerList, null);
    }

    // `sharedClass`, when given, is used for the first class instead of
    // a fresh one -- that is what lets two campaigns hang their lists off
    // ONE global class. Its budget row belongs to whoever created
    // it (the same class at the same level is the same row), so it is
    // not created again here.
    //
    // The character's owner is a PLAYER, and the campaign is owned by a
    // separate DM: the trail (spells-views D1) only renders -- and so only
    // resolves an editor's name -- for a row last changed by someone other
    // than the character's owner. A fixture where the two are one user
    // would never exercise it.
    private Fixture seed(String name, int classCount, int spellsPerList, CharacterClass sharedClass) {
        User owner = entityManager.persist(new User(null, "Owner " + name, "owner-" + name + "@spellbook.invalid",
                null, null, true, null, null));
        User dm = entityManager.persist(new User(null, "DM " + name, "dm-" + name + "@spellbook.invalid",
                null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign("Spellbook " + name, "code-sb-" + name,
                new ArrayList<>(List.of(dm, owner)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Spellbook " + name, false)));

        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(owner.getId());
        character.setName("Caster " + name);
        character.setIntelligence(18);
        character.setWisdom(16);
        character.setProficiencyBonus(3);
        entityManager.persist(character);

        List<Class> entries = new ArrayList<>();
        for (int i = 0; i < classCount; i++) {
            String className = (i == 0 ? "Wizard " : "Cleric ") + name;
            int level = i == 0 ? 5 : 3;
            CharacterClass linked;
            // The class the spell list names: the linked class, except for
            // the second entry (below), whose list names the global it
            // replaces.
            CharacterClass listClass;
            // I5: set only in the "else" branch below (a plain, freshly
            // created global class -- every fixture but the shared-class one
            // takes it for its first entry), so linking a subclass here
            // reaches every fixture this test seeds uniformly and can't
            // break the small/large or one-class/two-classes equalities.
            Subclass linkedSubclass = null;
            if (i == 0 && sharedClass != null) {
                linked = sharedClass;
                listClass = linked;
            } else if (i == 1) {
                // The second entry is what V28 leaves a dual-linked Cleric
                // with: a homebrew class replacing a global with a source
                // key, while the DM's spell list still names the global.
                // Reaching that list (D8) and reading rulesKey() must both
                // come from the fetch-joined replacesClass, not a lazy load
                // per entry -- the one/two-class equality below catches it.
                CharacterClass global = new CharacterClass(null, null, className, new ArrayList<>());
                global.setSourceKey("cleric");
                global.setCasterProgression(CasterProgression.FULL);
                entityManager.persist(global);
                linked = new CharacterClass(null, campaign.getId(), className + " (Homebrew)", new ArrayList<>());
                linked.setCasterProgression(CasterProgression.FULL);
                linked.setReplacesClass(global);
                entityManager.persist(linked);
                listClass = global;

                ClassSpellBudget budget = new ClassSpellBudget();
                budget.setCharacterClass(linked);
                budget.setClassLevel(level);
                budget.setCantripsKnown(3);
                entityManager.persist(budget);

                // I5: this entry ALSO links a subclass, so the subclass-
                // linked-entry count scales with classCount (1 for the
                // one-class fixtures, 2 here) -- necessary for the one/two-
                // class equality below to actually catch a per-entry N+1 if
                // findEntriesWithSpellcasting's linkedSubclass fetch
                // regressed (a constant one-subclass-per-fixture count, as
                // the "else" branch alone would give every fixture, cannot:
                // an extra query added equally to both sides of an equality
                // assertion never fails it). D9: a homebrew class gets no
                // subclasses of its own, so this mirrors
                // SubclassBudgetTest.homebrewReplacementEntryStillResolves-
                // GlobalSubclassRow -- the row lives under the GLOBAL class,
                // resolved by I1's subclass-id-only lookup.
                Subclass globalSubclass = new Subclass(null, global, null, "Subclass " + className);
                entityManager.persist(globalSubclass);
                ClassSpellBudget subclassBudget = new ClassSpellBudget();
                subclassBudget.setCharacterClass(global);
                subclassBudget.setSubclass(globalSubclass);
                subclassBudget.setClassLevel(level);
                subclassBudget.setCantripsKnown(9);
                entityManager.persist(subclassBudget);
                linkedSubclass = globalSubclass;
            } else {
                linked = new CharacterClass(null, null, className, new ArrayList<>());
                linked.setCasterProgression(CasterProgression.FULL);
                entityManager.persist(linked);
                listClass = linked;

                ClassSpellBudget budget = new ClassSpellBudget();
                budget.setCharacterClass(linked);
                budget.setClassLevel(level);
                budget.setCantripsKnown(3);
                entityManager.persist(budget);

                // I5: a subclass-linked entry, so findEntriesWithSpellcasting's
                // left-joined linkedSubclass is really exercised -- without
                // it, CasterProgressionResolver.resolve's
                // linkedSubclass.getCasterProgression() read (a non-id field,
                // unlike a bare getId()) would lazy-load the proxy once per
                // such entry, an N+1 the small/large and one/two-class
                // equalities below would catch. The subclass's own
                // progression is left null on purpose -- it defers to the
                // class's FULL (CasterProgressionResolver), so this entry
                // stays a caster either way. Its budget row (I1: resolved by
                // subclass id, exercising the new
                // findBySubclass_IdInAndClassLevelIn query) carries a
                // DIFFERENT cantrips count than the class's own row above, so
                // a resolveBudget regression that fell back to the class row
                // instead of preferring the subclass row would be visible if
                // this test asserted the value (it doesn't; see spellbookOf's
                // isNotNull check) -- kept anyway as the realistic shape.
                linkedSubclass = new Subclass(null, linked, null, "Subclass " + className);
                entityManager.persist(linkedSubclass);
                ClassSpellBudget subclassBudget = new ClassSpellBudget();
                subclassBudget.setCharacterClass(linked);
                subclassBudget.setSubclass(linkedSubclass);
                subclassBudget.setClassLevel(level);
                subclassBudget.setCantripsKnown(7);
                entityManager.persist(subclassBudget);

                // E2 task 4: ONE GRANTED feature on the first class entry,
                // carrying a Passive+SpellEffect, so `granted`'s reachability
                // walk (linkedClass.features -> feature.passives ->
                // passive.spellEffects) is really exercised here -- without
                // it, every fixture's features list stays empty and those
                // three SUBSELECTs never fire, so a regression that turned
                // any of them into a per-entry query would go uncaught. Added
                // once, on i == 0 only, so it costs the SAME statement in
                // every fixture this file seeds (single class, two classes,
                // small, large) and never disturbs the equalities below.
                if (i == 0) {
                    Feature grantedFeature = new Feature(null, linked, 1, "d", null, null,
                            new ArrayList<>(), new ArrayList<>());
                    grantedFeature.setName("Granted Feature " + name);
                    entityManager.persist(grantedFeature);
                    Passive grantedPassive = new Passive(null, grantedFeature, "Granted Passive " + name, "d",
                            new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
                    entityManager.persist(grantedPassive);
                    SpellEffect grantedEffect = new SpellEffect();
                    grantedEffect.setPassive(grantedPassive);
                    grantedEffect.setSpell(spell(campaign.getId(), "Granted Spell " + name, 0));
                    grantedEffect.setAccessType(SpellAccessType.ALWAYS_PREPARED);
                    entityManager.persist(grantedEffect);
                }
            }

            Class entry = new Class();
            entry.setCharacter(character);
            entry.setName(className);
            entry.setLinkedClass(linked);
            entry.setLinkedSubclass(linkedSubclass);
            entry.setLevel(level);
            entityManager.persist(entry);
            entries.add(entry);

            SpellClass spellcasting = new SpellClass();
            spellcasting.setCharacterClass(entry);
            spellcasting.setName(className);
            spellcasting.setSpellcastingAbility(i == 0 ? Ability.INT : Ability.WIS);
            entityManager.persist(spellcasting);

            // The first spell on every list is a CANTRIP, so the available
            // side really reads Spell.upcastRows (only a cantrip carries a
            // resolved block) and a regression to one upcast query per
            // spell still shows up in the count.
            List<Spell> spells = new ArrayList<>();
            for (int s = 0; s < spellsPerList; s++) {
                spells.add(spell(campaign.getId(), className + " spell " + s, s == 0 ? 0 : 1 + (s % 3)));
            }
            entityManager.persist(new SpellList(null, campaign.getId(), className + " list",
                    List.of(listClass), spells));

            // Every EVEN-indexed spell on this list is prepared through this
            // class BY THE DM, so each of those rows carries a trail naming
            // the DM, and the NUMBER of such rows scales with the fixture
            // (classes x dmRowsPerList). That is what lets this test see the
            // trail at all: resolving the editor's name once per entry -- a
            // per-row user lookup -- costs more statements for the large
            // fixture than for the small one and fails the equality below.
            // Rows built through the 5-arg constructor alone leave
            // lastModifiedBy null, and name resolution never runs.
            //
            // Only half, deliberately: a spell with a row is loaded by the
            // row query, a spell without one only by the list lookup
            // (spellRepository.findAllById), and each load path fires its
            // own SUBSELECT for damages and upcast rows. Giving EVERY list
            // spell a row would retire the second path from this test --
            // measured, it drops the count by two and stops guarding it.
            for (int s = 0; s < spells.size(); s += 2) {
                Spell listed = spells.get(s);
                CharacterSpell row = new CharacterSpell(null, character, listed, true, true);
                row.setCharacterClass(entry);
                row.setLastModifiedBy(dm.getId());
                row.setLastModifiedAt(Instant.now());
                entityManager.persist(row);
            }

            // The same number again of OFF-list spells, each unprepared by
            // a DIFFERENT editor whose id matches no user at all -- a DM who
            // has since left, say (lastModifiedBy is a bare id, no foreign
            // key, so this is a normal state). They surface in the unlisted
            // bucket, marked but unnamed.
            //
            // Needed because the DM rows above cannot catch every per-row
            // lookup: the DM is already in the persistence context (loaded
            // with the campaign), so userRepository.findById(dmId) per entry
            // is a first-level-cache hit and costs NO statement. An id that
            // matches nobody is never cached, so a per-row findById costs
            // one statement per row here, and the count grows with the
            // fixture.
            for (int s = 0; s < spells.size(); s += 2) {
                Spell granted = spell(campaign.getId(), className + " grant " + s, 1 + (s % 3));
                CharacterSpell row = new CharacterSpell(null, character, granted, false, true);
                row.setCharacterClass(entry);
                row.setLastModifiedBy(NOBODY_ID_BASE + (++nobodyIds));
                row.setLastModifiedAt(Instant.now());
                entityManager.persist(row);
            }
        }

        // Two prepared rows on the first class entry: one cantrip and one
        // levelled spell, so the per-class counters have something to count
        // and the prepared branch really loads its spells. These two are
        // never-changed rows (no trail), on no list (the unlisted bucket).
        Spell cantrip = spell(campaign.getId(), "Cantrip " + name, 0);
        Spell levelled = spell(campaign.getId(), "Levelled " + name, 3);
        for (Spell prepared : List.of(cantrip, levelled)) {
            CharacterSpell row = new CharacterSpell(null, character, prepared, true, true);
            row.setCharacterClass(entries.get(0));
            entityManager.persist(row);
        }

        entityManager.flush();
        return new Fixture(campaign.getId(), owner.getId(), dm.getName(), character.getId(), classCount,
                spellsPerList);
    }

    // Every spell carries a damage row and two upcast rows, so a fetch
    // strategy that regressed to one query per spell for either of them
    // shows up in the count.
    private Spell spell(Long campaignId, String name, int level) {
        Spell spell = new Spell(null, campaignId, name, level, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 60, null, null, null, true, true, false, null, false, false, 0,
                DurationUnit.INSTANTANEOUS, "A test spell.", "");
        Damage damage = new Damage();
        damage.setSpell(spell);
        damage.setAmount(8);
        damage.setDie(DamageDie.D6);
        damage.setDamageType(DamageTypes.FIRE);
        spell.getDamages().add(damage);
        for (int upcastLevel : new int[]{4, 5}) {
            SpellUpcastRow row = new SpellUpcastRow();
            row.setSpell(spell);
            row.setLevel(upcastLevel);
            row.setDieAmount(8 + upcastLevel);
            spell.getUpcastRows().add(row);
        }
        entityManager.persist(spell);
        return spell;
    }
}

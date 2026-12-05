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
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Classes.services.ClassEntryAssignmentService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.ClassEntryDTO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

// The DM class-entries list (ClassEntryAssignmentService.list) maps every
// entry of a campaign's characters, each one carrying its own Character
// (entry.character) and its own linked class (entry.linkedClass) --
// both plain @ManyToOne (Class.java). Its statement count must not grow
// with the number of entries.
//
// Mirrors InventoryListQueryCountTest / SpellbookQueryCountTest, the
// in-house precedent for this shape of test.
@Import({ClassEntryAssignmentService.class, SubclassCatalog.class,
        org.wolvitor.CharacterSheet.services.ImportAdjustmentService.class,
        org.wolvitor.CharacterSheet.derived.SheetCalculator.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class ClassEntryAssignmentServiceQueryCountTest extends PostgresMigrationTestBase {

    // A little above today's count; one query per entry (for its character)
    // plus one more per LINKED entry (for its class) would blow through this
    // well before 5 entries.
    private static final long MAX_STATEMENTS = 6;

    @Autowired
    private ClassEntryAssignmentService classEntryAssignmentService;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private record Fixture(Long campaignId, Long dmId, int entries) {
    }

    // The payload scales with the fixture; the statement count must not.
    @Test
    void theClassEntriesListTakesTheSameNumberOfStatementsFor1And5Entries() {
        Fixture small = seed("small", 1);
        Fixture large = seed("large", 5);

        long forSmall = statementsFor(() -> listOf(small));
        long forLarge = statementsFor(() -> listOf(large));

        assertThat(forLarge).isEqualTo(forSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    // The measured call really maps what it loaded: every entry's character
    // name and class name (both read off the lazy associations the entity
    // graph must have fetched) are asserted, not just the row count -- a
    // regression that stopped loading one of them would NPE here rather than
    // silently lowering the statement count.
    private int listOf(Fixture fixture) {
        @SuppressWarnings("unchecked")
        List<ClassEntryDTO> entries = (List<ClassEntryDTO>) ((ResponseEntity<?>)
                classEntryAssignmentService.list(fixture.campaignId(), fixture.dmId())).getBody();
        assertThat(entries).hasSize(fixture.entries());
        assertThat(entries).allSatisfy(entry -> {
            assertThat(entry.getCharacterName()).isNotBlank();
            assertThat(entry.getClassName()).isNotBlank();
        });
        // Every entry but the last of each fixture is linked (see seed);
        // the last is deliberately unlinked so the entity graph's LEFT JOIN
        // on linkedClass -- not an INNER JOIN that would silently drop it --
        // is what this test is really proving.
        assertThat(entries).filteredOn(entry -> entry.getClassId() == null).hasSize(1);
        // Every second linked entry has a subclass (see seed): entries 0, 2,
        // ... of the n - 1 linked ones, i.e. n / 2 of them. Its name is read
        // off the lazy linkedSubclass the entity graph must have fetched.
        assertThat(entries).filteredOn(entry -> entry.getLinkedSubclassName() != null)
                .hasSize(fixture.entries() / 2)
                .allSatisfy(entry -> assertThat(entry.getSubclassId()).isNotNull());
        return entries.size();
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

    // --- fixture: n entries, each its own Character and its own
    // CharacterClass (alternating global/homebrew), so nothing rides the
    // first-level cache across rows -- the last entry is left unlinked.

    private Fixture seed(String name, int entryCount) {
        User dm = entityManager.persist(new User(null, "DM " + name, "dm-" + name + "@query-count.invalid",
                null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign("Class Entries " + name, "code-ce-" + name,
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Class Entries " + name, false)));

        for (int i = 0; i < entryCount; i++) {
            Character character = new Character();
            character.setCampaignId(campaign.getId());
            character.setOwnerId(dm.getId());
            character.setName("Character " + name + " " + i);
            entityManager.persist(character);

            boolean lastOfFixture = i == entryCount - 1;
            CharacterClass linked = null;
            if (!lastOfFixture) {
                linked = i % 2 == 0
                        ? new CharacterClass(null, null, "Global " + name + " " + i, new ArrayList<>())
                        : new CharacterClass(null, campaign.getId(), "Homebrew " + name + " " + i, new ArrayList<>());
                entityManager.persist(linked);
            }

            // D12: every second linked entry also links a subclass of its
            // class, whose name the DTO reads off the lazy linkedSubclass.
            Subclass subclass = null;
            if (!lastOfFixture && i % 2 == 0) {
                subclass = new Subclass(null, linked, linked.getCampaignId(),
                        "Subclass " + name + " " + i);
                entityManager.persist(subclass);
            }

            Class entry = new Class();
            entry.setCharacter(character);
            entry.setName(lastOfFixture ? "Unlinked " + name : linked.getName());
            entry.setLinkedClass(linked);
            entry.setLinkedSubclass(subclass);
            entry.setLevel(1 + i);
            entityManager.persist(entry);
        }

        entityManager.flush();
        return new Fixture(campaign.getId(), dm.getId(), entryCount);
    }
}

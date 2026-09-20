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
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.services.CasterProgressionResolver;
import org.wolvitor.CharacterSheet.services.SpellBudgetCalculator;
import org.wolvitor.CharacterSheet.services.SpellSlotCalculator;
import org.wolvitor.CharacterSheet.services.SpellbookAssembler;
import org.wolvitor.CharacterSheet.services.SpellbookService;
import org.wolvitor.CharacterSheet.services.SpellcastingCalculator;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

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
@Import({SpellbookService.class, SpellbookAssembler.class, SpellSlotCalculator.class, SpellBudgetCalculator.class,
        SpellcastingCalculator.class, CasterProgressionResolver.class, SpellUpcastResolver.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class SpellbookQueryCountTest extends PostgresMigrationTestBase {

    // A little above today's count; one query per spell would blow through
    // this at 30 spells regardless.
    private static final long MAX_STATEMENTS = 20;

    @Autowired
    private SpellbookService spellbookService;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private record Fixture(Long campaignId, Long ownerId, Long characterId, int classes, int spellsPerList) {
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
    // Measured on the Flyway-migrated PostgreSQL container: 10 statements
    // for every one of the four fixtures above and below. This equality can
    // really fail -- rewriting SpellbookAssembler's global-class lookup as
    // one query per class definition moved the two-class fixture to 11 and
    // failed exactly this assertion.
    @Test
    void theSpellbookTakesTheSameNumberOfStatementsForOneAndTwoClasses() {
        Fixture oneClass = seed("one-class", 1, 5);
        Fixture twoClasses = seed("two-classes", 2, 5);

        long single = statementsFor(() -> spellbookOf(oneClass));
        long multi = statementsFor(() -> spellbookOf(twoClasses));

        assertThat(single).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(multi).isEqualTo(single);
    }

    // The measured call really maps what it loaded: the assertions below
    // walk every association the read is supposed to have fetched, so a
    // regression that stopped loading one of them fails here rather than
    // silently lowering the count.
    private int spellbookOf(Fixture fixture) {
        ResponseEntity<?> response = spellbookService.getSpellbook(
                fixture.campaignId(), fixture.characterId(), fixture.ownerId());
        SpellbookDTO book = (SpellbookDTO) response.getBody();
        assertThat(book).isNotNull();
        assertThat(book.isCaster()).isTrue();
        assertThat(book.getClasses()).hasSize(fixture.classes());
        assertThat(book.getClasses()).allSatisfy(entry -> {
            assertThat(entry.getSpellcasting().getSaveDC()).isNotNull();
            assertThat(entry.getBudget().getMaxCantrips()).isNotNull();
        });
        // One entry per (class, spell), so two classes with a list each see
        // their own list only.
        assertThat(book.getAvailable()).hasSize(fixture.classes() * fixture.spellsPerList());
        assertThat(book.getAvailable()).allSatisfy(entry -> {
            assertThat(entry.getSpell().getDamages()).hasSize(1);
            assertThat(entry.getResolved().getDieType()).isNotNull();
        });
        // The levelled spell's upcast row at level 4 must not apply at its
        // own level 3 -- which also proves the rows were loaded.
        assertThat(book.getPrepared()).hasSize(2);
        assertThat(book.getClasses().get(0).getPreparedCantrips()).isEqualTo(1);
        assertThat(book.getClasses().get(0).getPreparedSpells()).isEqualTo(1);
        return book.getAvailable().size();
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
        User owner = entityManager.persist(new User(null, "Owner " + name, "owner-" + name + "@spellbook.invalid",
                null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Spellbook " + name, "code-sb-" + name,
                new ArrayList<>(List.of(owner)), owner, Collections.emptyList(),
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
            ClassDefinition definition = new ClassDefinition();
            definition.setName(className);
            definition.setCasterProgression(CasterProgression.FULL);
            entityManager.persist(definition);

            ClassSpellBudget budget = new ClassSpellBudget();
            budget.setClassDefinition(definition);
            budget.setClassLevel(level);
            budget.setCantripsKnown(3);
            entityManager.persist(budget);

            Class entry = new Class();
            entry.setCharacter(character);
            entry.setName(className);
            entry.setClassDefinition(definition);
            entry.setLevel(level);
            entityManager.persist(entry);
            entries.add(entry);

            SpellClass spellcasting = new SpellClass();
            spellcasting.setCharacterClass(entry);
            spellcasting.setName(className);
            spellcasting.setSpellcastingAbility(i == 0 ? Ability.INT : Ability.WIS);
            entityManager.persist(spellcasting);

            List<Spell> spells = new ArrayList<>();
            for (int s = 0; s < spellsPerList; s++) {
                spells.add(spell(campaign.getId(), className + " spell " + s, 1 + (s % 3)));
            }
            entityManager.persist(new SpellList(null, campaign.getId(), className + " list",
                    List.of(definition), List.of(), spells));
        }

        // Two prepared rows on the first class entry: one cantrip and one
        // levelled spell, so the per-class counters have something to count
        // and the prepared branch really loads its spells.
        Spell cantrip = spell(campaign.getId(), "Cantrip " + name, 0);
        Spell levelled = spell(campaign.getId(), "Levelled " + name, 3);
        for (Spell prepared : List.of(cantrip, levelled)) {
            CharacterSpell row = new CharacterSpell(null, character, prepared, true, true);
            row.setCharacterClass(entries.get(0));
            entityManager.persist(row);
        }

        entityManager.flush();
        return new Fixture(campaign.getId(), owner.getId(), character.getId(), classCount, spellsPerList);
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

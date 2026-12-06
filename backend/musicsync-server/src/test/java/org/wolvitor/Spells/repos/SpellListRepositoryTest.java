package org.wolvitor.Spells.repos;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SpellListRepositoryTest {

    @Autowired
    private SpellListRepository spellListRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private CharacterClassRepository characterClassRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void savesAndReloadsClassAndSpellAssociations() {
        CharacterClass wizard = characterClassRepository.save(globalWizard());
        CharacterClass homebrewCaster = characterClassRepository.save(
                new CharacterClass(null, 1L, "Runeblade", new ArrayList<>()));
        Spell fireball = spellRepository.save(fireball());

        SpellList list = new SpellList(null, 1L, "Standard Wizard List",
                List.of(wizard, homebrewCaster), List.of(fireball));
        SpellList saved = spellListRepository.save(list);

        Optional<SpellList> reloaded = spellListRepository.findById(saved.getId());

        assertThat(reloaded).isPresent();
        assertThat(reloaded.get().getClasses()).extracting(CharacterClass::getName)
                .containsExactly("Wizard", "Runeblade");
        assertThat(reloaded.get().getSpells()).extracting(Spell::getName)
                .containsExactly("Fireball");
        assertThat(spellListRepository.existsByClasses_Id(homebrewCaster.getId())).isTrue();
        assertThat(spellListRepository.existsByClasses_Id(wizard.getId())).isTrue();
    }

    // The spellbook's reachability query: one row per (class, spell), only
    // for lists of the character's campaign and only for the classes asked.
    @Test
    void findSpellIdsByClassIdsIsScopedToTheCampaignAndTheClassesAsked() {
        CharacterClass wizard = characterClassRepository.save(globalWizard());
        CharacterClass runeblade = characterClassRepository.save(
                new CharacterClass(null, 1L, "Runeblade", new ArrayList<>()));
        Spell fireball = spellRepository.save(fireball());
        spellListRepository.save(new SpellList(null, 1L, "Ours",
                new ArrayList<>(List.of(wizard, runeblade)), new ArrayList<>(List.of(fireball))));
        spellListRepository.save(new SpellList(null, 1L, "Also ours",
                new ArrayList<>(List.of(wizard)), new ArrayList<>(List.of(fireball))));
        spellListRepository.save(new SpellList(null, 2L, "Theirs",
                new ArrayList<>(List.of(wizard)), new ArrayList<>(List.of(fireball))));

        List<ClassSpellRow> rows = spellListRepository.findSpellIdsByClassIds(1L, List.of(wizard.getId()));

        assertThat(rows).containsExactly(new ClassSpellRow(wizard.getId(), fireball.getId()));
    }

    private static CharacterClass globalWizard() {
        CharacterClass wizard = new CharacterClass(null, null, "Wizard", new ArrayList<>());
        wizard.setSourceKey("wizard");
        wizard.setCasterProgression(CasterProgression.FULL);
        return wizard;
    }

    private static Spell fireball() {
        return new Spell(null, null, "Fireball", 3,
                SpellSchool.EVOCATION, CastingTime.ACTION, 1, RangeType.RANGED, 150,
                AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0,
                DurationUnit.INSTANTANEOUS, "A bright streak...", "");
    }

    @Test
    void findByCampaignIdAndExistsByNameWork() {
        spellListRepository.save(new SpellList(null, 1L, "Standard Wizard List",
                new ArrayList<>(), new ArrayList<>()));
        spellListRepository.save(new SpellList(null, 2L, "Other Campaign List",
                new ArrayList<>(), new ArrayList<>()));

        List<SpellList> campaignOneLists = spellListRepository.findByCampaignId(1L);

        assertThat(campaignOneLists).extracting(SpellList::getName).containsExactly("Standard Wizard List");
        assertThat(spellListRepository.existsByCampaignIdAndNameIgnoreCase(1L, "standard wizard list")).isTrue();
        assertThat(spellListRepository.existsByCampaignIdAndNameIgnoreCase(2L, "standard wizard list")).isFalse();
    }

    // SpellListManagementService.setClasses/setSpells are "replace the whole
    // set" operations, and their unit tests only observe the in-memory
    // collection on a mocked repository -- which would pass just as happily
    // if Hibernate appended to the join table instead of replacing it. This
    // forces a real save+reload to prove the old join row is gone.
    @Test
    void replacingSpellsCollectionReplacesJoinTableRows() {
        Spell fireball = spellRepository.save(new Spell(null, null, "Fireball", 3,
                SpellSchool.EVOCATION, CastingTime.ACTION, 1, RangeType.RANGED, 150,
                AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0,
                DurationUnit.INSTANTANEOUS, "A bright streak...", ""));
        Spell magicMissile = spellRepository.save(new Spell(null, null, "Magic Missile", 1,
                SpellSchool.EVOCATION, CastingTime.ACTION, 1, RangeType.RANGED, 120,
                AreaOfEffectShape.NONE, null, null, true, true, false,
                null, false, false, 0,
                DurationUnit.INSTANTANEOUS, "Three glowing darts...", ""));

        SpellList list = spellListRepository.save(new SpellList(null, 1L, "Test List",
                new ArrayList<>(), new ArrayList<>(List.of(fireball))));
        spellListRepository.flush();
        entityManager.clear();

        SpellList reloaded = spellListRepository.findById(list.getId()).orElseThrow();
        reloaded.setSpells(new ArrayList<>(List.of(magicMissile)));
        spellListRepository.saveAndFlush(reloaded);
        entityManager.clear();

        SpellList reReloaded = spellListRepository.findById(list.getId()).orElseThrow();
        assertThat(reReloaded.getSpells()).extracting(Spell::getName).containsExactly("Magic Missile");
    }

    @Test
    void replacingClassesCollectionReplacesJoinTableRows() {
        CharacterClass runeblade = characterClassRepository.save(
                new CharacterClass(null, 1L, "Runeblade", new ArrayList<>()));
        CharacterClass stormcaller = characterClassRepository.save(
                new CharacterClass(null, 1L, "Stormcaller", new ArrayList<>()));

        SpellList list = spellListRepository.save(new SpellList(null, 1L, "Homebrew List",
                new ArrayList<>(List.of(runeblade)), new ArrayList<>()));
        spellListRepository.flush();
        entityManager.clear();

        SpellList reloaded = spellListRepository.findById(list.getId()).orElseThrow();
        reloaded.setClasses(new ArrayList<>(List.of(stormcaller)));
        spellListRepository.saveAndFlush(reloaded);
        entityManager.clear();

        SpellList reReloaded = spellListRepository.findById(list.getId()).orElseThrow();
        assertThat(reReloaded.getClasses()).extracting(CharacterClass::getName)
                .containsExactly("Stormcaller");
        assertThat(spellListRepository.existsByClasses_Id(runeblade.getId())).isFalse();
    }
}

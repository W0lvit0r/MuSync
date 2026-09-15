package org.wolvitor.Spells.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.enums.AreaOfEffectShape;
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
    private ClassDefinitionRepository classDefinitionRepository;
    @Autowired
    private CharacterClassRepository characterClassRepository;

    @Test
    void savesAndReloadsClassAndSpellAssociations() {
        ClassDefinition wizard = classDefinitionRepository.save(
                new ClassDefinition(null, "Wizard", new ArrayList<>(), null));
        CharacterClass homebrewCaster = characterClassRepository.save(
                new CharacterClass(null, 1L, "Runeblade", new ArrayList<>()));
        Spell fireball = spellRepository.save(new Spell(null, null, "Fireball", 3,
                SpellSchool.EVOCATION, CastingTime.ACTION, 1, RangeType.RANGED, 150,
                AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0,
                DurationUnit.INSTANTANEOUS, "A bright streak...", ""));

        SpellList list = new SpellList(null, 1L, "Standard Wizard List",
                List.of(wizard), List.of(homebrewCaster), List.of(fireball));
        SpellList saved = spellListRepository.save(list);

        Optional<SpellList> reloaded = spellListRepository.findById(saved.getId());

        assertThat(reloaded).isPresent();
        assertThat(reloaded.get().getGlobalClasses()).extracting(ClassDefinition::getName)
                .containsExactly("Wizard");
        assertThat(reloaded.get().getHomebrewClasses()).extracting(CharacterClass::getName)
                .containsExactly("Runeblade");
        assertThat(reloaded.get().getSpells()).extracting(Spell::getName)
                .containsExactly("Fireball");
    }

    @Test
    void findByCampaignIdAndExistsByNameWork() {
        spellListRepository.save(new SpellList(null, 1L, "Standard Wizard List",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        spellListRepository.save(new SpellList(null, 2L, "Other Campaign List",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));

        List<SpellList> campaignOneLists = spellListRepository.findByCampaignId(1L);

        assertThat(campaignOneLists).extracting(SpellList::getName).containsExactly("Standard Wizard List");
        assertThat(spellListRepository.existsByCampaignIdAndNameIgnoreCase(1L, "standard wizard list")).isTrue();
        assertThat(spellListRepository.existsByCampaignIdAndNameIgnoreCase(2L, "standard wizard list")).isFalse();
    }
}

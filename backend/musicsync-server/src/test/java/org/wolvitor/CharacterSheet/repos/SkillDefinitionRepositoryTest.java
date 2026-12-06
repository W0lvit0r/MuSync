package org.wolvitor.CharacterSheet.repos;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SkillDefinitionRepositoryTest {

    @Autowired
    private SkillDefinitionRepository repository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void findStandardReturnsOnlyDefinitionsWithAViewEachOnce() {
        SkillDefinition athletics = repository.save(new SkillDefinition(null, "Athletics", Ability.STR,
                new HashSet<>(Set.of(CharacterSheetView.COMBAT, CharacterSheetView.EXPLORATION))));
        repository.save(new SkillDefinition(null, "Homebrew Knack", Ability.INT, new HashSet<>()));
        SkillDefinition stealth = repository.save(new SkillDefinition(null, "Stealth", Ability.DEX,
                new HashSet<>(Set.of(CharacterSheetView.COMBAT))));
        entityManager.flush();
        entityManager.clear();

        List<SkillDefinition> standard = repository.findStandard();

        assertThat(standard).extracting(SkillDefinition::getId)
                .containsExactlyInAnyOrder(athletics.getId(), stealth.getId());
    }
}

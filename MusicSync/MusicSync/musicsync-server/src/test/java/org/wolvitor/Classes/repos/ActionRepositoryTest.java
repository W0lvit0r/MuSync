package org.wolvitor.Classes.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.enums.ActionType;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ActionRepositoryTest {

    @Autowired
    private CharacterClassRepository characterClassRepository;

    @Autowired
    private FeatureRepository featureRepository;

    @Autowired
    private ActionRepository actionRepository;

    @Test
    void existsByParentActionIdReflectsWhetherAnActionHasChildren() {
        CharacterClass clazz = characterClassRepository.save(new CharacterClass(null, 1L, "Cleric", new ArrayList<>(), null));
        Feature feature = featureRepository.save(new Feature(null, clazz, 2, "Channel Divinity", 1, org.wolvitor.enums.RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>()));
        Action parent = actionRepository.save(new Action(null, feature, ActionType.ACTION, false, "Channel Divinity", null, null, null, null, null, new ArrayList<>()));

        assertThat(actionRepository.existsByParentAction_Id(parent.getId())).isFalse();

        actionRepository.save(new Action(null, feature, ActionType.ACTION, false, "Turn Undead", parent, null, null, null, null, new ArrayList<>()));

        assertThat(actionRepository.existsByParentAction_Id(parent.getId())).isTrue();
    }
}

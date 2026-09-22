package org.wolvitor.Classes.services;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.SettingsRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.RegainAt;

import java.util.ArrayList;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

// Real Hibernate/H2-backed test (no mocks) for removeAction's
// child-orphaning behavior -- a Mockito-based test can pass on in-memory
// object state while still hiding a flush-time
// TransientObjectException/InvalidDataAccessApiUsageException, which is
// exactly what the mocked ClassManagementServiceTest missed the first time
// around. This test forces an actual save+flush against a real
// EntityManager to catch that class of bug.
@DataJpaTest
class ClassManagementServiceIntegrationTest {

    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private FeatureRepository featureRepository;
    @Autowired
    private ActionRepository actionRepository;
    @Autowired
    private CampaignRepository campaignRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SettingsRepository settingsRepository;
    @Autowired
    private org.wolvitor.Spells.repos.SpellListRepository spellListRepository;
    @Autowired
    private org.wolvitor.Classes.repos.PassiveRepository passiveRepository;
    @Autowired
    private org.wolvitor.Classes.repos.ModificationEffectRepository modificationEffectRepository;
    @Autowired
    private org.wolvitor.Classes.repos.ConditionEffectRepository conditionEffectRepository;
    @Autowired
    private org.wolvitor.Classes.repos.SpellEffectRepository spellEffectRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private org.wolvitor.Spells.repos.SpellRepository spellRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository characterClassEntryRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository classSpellBudgetRepository;
    @Autowired
    private EntityManager entityManager;

    private ClassManagementService service() {
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository);
        return new ClassManagementService(characterClassRepository, featureRepository, actionRepository,
                campaignRepository, spellListRepository, passiveRepository, characterClassEntryRepository,
                classSpellBudgetRepository, rules, new ClassCopier(),
                new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules));
    }

    @Test
    void removeActionOnAContainerWithRealChildrenDoesNotThrowOnFlush() {
        User dm = userRepository.save(new User(null, "DM", "dm@example.invalid", null, null, true, null));
        SettingsEntity settings = settingsRepository.save(new SettingsEntity(null, "Test Campaign", false));
        Campaign campaign = campaignRepository.save(new Campaign(
                "Test Campaign", "code-1", Collections.singletonList(dm), dm, Collections.emptyList(), settings));

        CharacterClass clazz = characterClassRepository.save(new CharacterClass(null, campaign.getId(), "Cleric", new ArrayList<>()));
        Feature feature = featureRepository.save(new Feature(null, clazz, 2, "Channel Divinity", 1, RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>()));
        Action container = actionRepository.save(new Action(null, feature, ActionType.ACTION, false, "Channel Divinity", null, null, null, null, null, new ArrayList<>()));
        Action child = actionRepository.save(new Action(null, feature, ActionType.ACTION, false, "Turn Undead", container, null, null, null, null, new ArrayList<>()));
        feature.setActions(new ArrayList<>(java.util.List.of(container, child)));
        featureRepository.save(feature);
        entityManager.flush();
        entityManager.clear();

        Long containerId = container.getId();
        Long childId = child.getId();

        assertThatCode(() -> {
            ResponseEntity<?> response = service().removeAction(campaign.getId(), dm.getId(), clazz.getId(), feature.getId(), containerId);
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            entityManager.flush();
        }).doesNotThrowAnyException();

        entityManager.clear();
        Action reloadedChild = actionRepository.findById(childId).orElseThrow();
        assertThat(reloadedChild.getParentAction()).isNull();
        assertThat(actionRepository.findById(containerId)).isEmpty();
    }
}

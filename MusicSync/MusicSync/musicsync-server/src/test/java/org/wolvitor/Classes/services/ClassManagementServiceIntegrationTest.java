package org.wolvitor.Classes.services;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.SettingsRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RegainAt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
    private org.wolvitor.Classes.repos.ProficiencyEffectRepository proficiencyEffectRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private org.wolvitor.Spells.repos.SpellRepository spellRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository characterClassEntryRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository classSpellBudgetRepository;
    @Autowired
    private org.wolvitor.Classes.repos.SubclassRepository subclassRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterPickRepository characterPickRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterFeatRepository characterFeatRepository;
    @Autowired
    private EntityManager entityManager;

    private ClassManagementService service() {
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        SubclassCatalog catalog = new SubclassCatalog(subclassRepository, characterClassRepository, characterClassEntryRepository);
        FeatureTreeOperations featureTree = new FeatureTreeOperations(featureRepository, actionRepository,
                passiveRepository, rules, catalog, skillDefinitionRepository, characterClassRepository);
        return new ClassManagementService(characterClassRepository, featureRepository, actionRepository,
                campaignRepository, spellListRepository, passiveRepository, characterClassEntryRepository,
                classSpellBudgetRepository, rules, new ClassCopier(), featureTree,
                subclassRepository, catalog,
                new org.wolvitor.CharacterSheet.services.ImportAdjustmentService(
                        new org.wolvitor.CharacterSheet.derived.SheetCalculator()),
                new PickedPartGuards(characterPickRepository, characterFeatRepository, featureTree,
                        new FeatPickRules(spellRepository, new org.wolvitor.Spells.services.ClassSpellLists(
                                spellListRepository, characterClassRepository))));
    }

    @Test
    void removeActionOnAContainerWithRealChildrenDoesNotThrowOnFlush() {
        User dm = userRepository.save(new User(null, "DM", "dm@example.invalid", null, null, true, null, null));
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

    private Campaign campaignWithDm(User dm, String code) {
        SettingsEntity settings = settingsRepository.save(new SettingsEntity(null, "Test Campaign", false));
        return campaignRepository.save(new Campaign(
                "Test Campaign", code, Collections.singletonList(dm), dm, Collections.emptyList(), settings));
    }

    // removeFeature deletes through FeatureTreeOperations
    // (featureRepository.delete after detaching it from the class); the
    // feature's actions and passives must go with it on a real flush.
    @Test
    void removeFeatureWithAnActionAndAPassiveDeletesTheWholeSubtreeOnFlush() {
        User dm = userRepository.save(new User(null, "DM", "dm@example.invalid", null, null, true, null, null));
        Campaign campaign = campaignWithDm(dm, "code-2");
        CharacterClass clazz = characterClassRepository.save(new CharacterClass(null, campaign.getId(), "Fighter", new ArrayList<>()));
        Feature feature = new Feature(null, clazz, 1, "Second Wind", 1, RegainAt.SHORT_REST, new ArrayList<>(), new ArrayList<>());
        feature.setName("Second Wind");
        feature.getActions().add(new Action(null, feature, ActionType.BONUS_ACTION, false, "Heal", null, null, null, null, null, new ArrayList<>()));
        feature.getPassives().add(new Passive(null, feature, "Tough", "desc", new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        feature = featureRepository.save(feature);
        clazz.getFeatures().add(feature);
        entityManager.flush();
        entityManager.clear();
        Long featureId = feature.getId();
        Long actionId = feature.getActions().get(0).getId();
        Long passiveId = feature.getPassives().get(0).getId();

        ResponseEntity<?> response = service().removeFeature(campaign.getId(), dm.getId(), clazz.getId(), featureId);
        entityManager.flush();
        entityManager.clear();

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(featureRepository.findById(featureId)).isEmpty();
        assertThat(actionRepository.findById(actionId)).isEmpty();
        assertThat(passiveRepository.findById(passiveId)).isEmpty();
        assertThat(characterClassRepository.findById(clazz.getId()).orElseThrow().getFeatures()).isEmpty();
    }

    // An OPTION created through the options route and then removed: the
    // option row goes, its CHOICE and the CHOICE's step table stay.
    @Test
    void removingAnOptionDeletesOnlyTheOptionOnFlush() {
        User dm = userRepository.save(new User(null, "DM", "dm@example.invalid", null, null, true, null, null));
        Campaign campaign = campaignWithDm(dm, "code-3");
        CharacterClass clazz = characterClassRepository.save(new CharacterClass(null, campaign.getId(), "Fighter", new ArrayList<>()));
        FeatureRequestDTO choiceRequest = new FeatureRequestDTO(1, "Pick a fighting style.", null, null);
        choiceRequest.setName("Fighting Style");
        choiceRequest.setKind(FeatureKind.CHOICE);
        choiceRequest.setPickCounts(List.of(new PickCountRowDTO(1, 1)));
        assertThat(service().addFeature(campaign.getId(), dm.getId(), clazz.getId(), choiceRequest).getStatusCode().value()).isEqualTo(201);
        entityManager.flush();
        entityManager.clear();
        Long choiceId = characterClassRepository.findById(clazz.getId()).orElseThrow().getFeatures().get(0).getId();

        ResponseEntity<?> added = service().addOption(campaign.getId(), dm.getId(), clazz.getId(), choiceId,
                new OptionRequestDTO("Archery", "+2 to ranged attack rolls.", null, null));
        assertThat(added.getStatusCode().value()).isEqualTo(201);
        entityManager.flush();
        entityManager.clear();
        Feature reloadedChoice = featureRepository.findById(choiceId).orElseThrow();
        assertThat(reloadedChoice.getOptions()).hasSize(1);
        Long optionId = reloadedChoice.getOptions().get(0).getId();
        entityManager.clear();

        ResponseEntity<?> response = service().removeFeature(campaign.getId(), dm.getId(), clazz.getId(), optionId);
        entityManager.flush();
        entityManager.clear();

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(featureRepository.findById(optionId)).isEmpty();
        Feature choiceAfter = featureRepository.findById(choiceId).orElseThrow();
        assertThat(choiceAfter.getOptions()).isEmpty();
        assertThat(choiceAfter.getPickCounts()).hasSize(1);
    }
}

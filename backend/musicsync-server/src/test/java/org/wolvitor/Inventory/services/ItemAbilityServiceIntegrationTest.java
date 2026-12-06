package org.wolvitor.Inventory.services;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.SettingsRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Real Hibernate flushes (like ClassManagementServiceIntegrationTest): the
// Mockito test can't catch flush-time problems with orphan removal and
// re-parented sub-actions.
@DataJpaTest
class ItemAbilityServiceIntegrationTest {

    @Autowired
    private CampaignRepository campaignRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SettingsRepository settingsRepository;
    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private ActionRepository actionRepository;
    @Autowired
    private PassiveRepository passiveRepository;
    @Autowired
    private ModificationEffectRepository modificationEffectRepository;
    @Autowired
    private ConditionEffectRepository conditionEffectRepository;
    @Autowired
    private SpellEffectRepository spellEffectRepository;
    @Autowired
    private org.wolvitor.Classes.repos.ProficiencyEffectRepository proficiencyEffectRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private EntityManager entityManager;

    private ItemAbilityService service() {
        return new ItemAbilityService(campaignRepository, catalogItemRepository, actionRepository, passiveRepository,
                new ActionPassiveRules(actionRepository, modificationEffectRepository, conditionEffectRepository,
                        spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository));
    }

    @Test
    void removingAContainerActionWithSubActionsAndAPassiveFlushesCleanly() {
        User dm = userRepository.save(new User(null, "DM", "dm@example.invalid", null, null, true, null, null));
        SettingsEntity settings = settingsRepository.save(new SettingsEntity(null, "Test Campaign", false));
        Campaign campaign = campaignRepository.save(new Campaign(
                "Test Campaign", "code-items", Collections.singletonList(dm), dm, Collections.emptyList(), settings));
        CatalogItem ring = new CatalogItem(null, "Ring of Embers", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        ring.setCampaignId(campaign.getId());
        ring.setAttunable(true);
        Long ringId = catalogItemRepository.save(ring).getId();

        ItemAbilityService service = service();
        ActionRequestDTO containerRequest = new ActionRequestDTO(ActionType.ACTION, false, "Container", null, null, null, null, null, null);
        containerRequest.setName("Container");
        service.addAction(campaign.getId(), dm.getId(), ringId, containerRequest);
        Long containerId = catalogItemRepository.findById(ringId).orElseThrow().getActions().get(0).getId();
        ActionRequestDTO childRequest = new ActionRequestDTO(ActionType.ACTION, false, "Child", containerId, null, null, null, null, null);
        childRequest.setName("Child");
        service.addAction(campaign.getId(), dm.getId(), ringId, childRequest);
        service.addPassive(campaign.getId(), dm.getId(), ringId, new PassiveRequestDTO("Warmth", "Cozy.", List.of()));
        entityManager.flush();

        Long passiveId = catalogItemRepository.findById(ringId).orElseThrow().getPassives().get(0).getId();
        service.removeAction(campaign.getId(), dm.getId(), ringId, containerId);
        service.removePassive(campaign.getId(), dm.getId(), ringId, passiveId);
        entityManager.flush();
        entityManager.clear();

        List<Action> remaining = actionRepository.findAll();
        assertThat(remaining).singleElement().satisfies(action -> {
            assertThat(action.getDescription()).isEqualTo("Child");
            assertThat(action.getParentAction()).isNull();
        });
        assertThat(passiveRepository.count()).isZero();
    }
}

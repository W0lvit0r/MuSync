package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Inventory.services.ItemAbilityService;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.SpellEffectRequestDTO;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.UsesSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Task 5: useCost on feature actions and LIMITED spell effects (seeding spec
// D3). Fixture style copied from FeatureTreeOperationsTest (class/feature
// tree, ActionPassiveRules wiring) and ItemAbilityServiceTest (campaign/item
// wiring for the item-action rejection case).
@ExtendWith(MockitoExtension.class)
class UseCostValidationTest {

    @Mock
    private FeatureRepository featureRepository;
    @Mock
    private ActionRepository actionRepository;
    @Mock
    private PassiveRepository passiveRepository;
    @Mock
    private ModificationEffectRepository modificationEffectRepository;
    @Mock
    private ConditionEffectRepository conditionEffectRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;
    @Mock
    private org.wolvitor.Classes.repos.ProficiencyEffectRepository proficiencyEffectRepository;
    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private SubclassCatalog catalog;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;

    private FeatureTreeOperations ops;
    private ItemAbilityService itemService;

    @BeforeEach
    void setUp() {
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog, skillDefinitionRepository, null);
        itemService = new ItemAbilityService(campaignRepository, catalogItemRepository, actionRepository,
                passiveRepository, rules);
    }

    private static void assertBadRequest(ResponseEntity<?> response, String message) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", message));
    }

    private static CharacterClass homebrewClass() {
        return new CharacterClass(10L, 1L, "Fighter (Homebrew)", new ArrayList<>());
    }

    private static Feature feature(long id, CharacterClass owner) {
        Feature f = new Feature(id, owner, 1, "desc", null, null, new ArrayList<>(), new ArrayList<>());
        f.setName("Feature " + id);
        f.setKind(FeatureKind.GRANTED);
        owner.getFeatures().add(f);
        return f;
    }

    private static ActionRequestDTO actionRequest() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Second Wind", null,
                null, null, null, null, List.of());
        request.setName("Second Wind");
        return request;
    }

    // --- action useCost (FeatureTreeOperations.addAction/editAction) ---

    @Test
    void useCostDefaultsToOneWhenAbsent() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> {
            Action a = inv.getArgument(0);
            a.setId(30L);
            return a;
        });

        assertThat(ops.addAction(root, 20L, actionRequest())).isNull();

        assertThat(feat.getActions()).singleElement()
                .satisfies(a -> assertThat(a.getUseCost()).isEqualTo(1));
    }

    @Test
    void useCostMustBePositive() {
        CharacterClass root = homebrewClass();
        feature(20L, root);
        ActionRequestDTO request = actionRequest();
        request.setUseCost(0);

        assertBadRequest(ops.addAction(root, 20L, request), "useCost must be a positive integer");
    }

    @Test
    void useCostAboveOneNeedsFeatureUses() {
        CharacterClass root = homebrewClass();
        feature(20L, root); // no uses configured

        ActionRequestDTO request = actionRequest();
        request.setUseCost(2);

        assertBadRequest(ops.addAction(root, 20L, request), "useCost above 1 needs a feature with uses");
    }

    @Test
    void useCostAboveOneAllowedWithUses() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.FLAT);
        feat.setUsesFlat(5);
        feat.setRegainAt(RegainAt.LONG_REST);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> {
            Action a = inv.getArgument(0);
            a.setId(31L);
            return a;
        });

        ActionRequestDTO request = actionRequest();
        request.setUseCost(2);

        assertThat(ops.addAction(root, 20L, request)).isNull();

        assertThat(feat.getActions()).singleElement()
                .satisfies(a -> assertThat(a.getUseCost()).isEqualTo(2));
    }

    @Test
    void editActionAppliesUseCostThroughApplyActionEdit() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.FLAT);
        feat.setUsesFlat(5);
        feat.setRegainAt(RegainAt.LONG_REST);
        Action action = new Action(30L, feat, ActionType.BONUS_ACTION, false, "Second Wind", null, null, null,
                null, null, new ArrayList<>());
        action.setName("Second Wind");
        feat.getActions().add(action);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));

        ActionRequestDTO request = actionRequest();
        request.setUseCost(3);

        assertThat(ops.editAction(root, 20L, 30L, request)).isNull();

        assertThat(action.getUseCost()).isEqualTo(3);
    }

    @Test
    void editActionOmittingUseCostPreservesExistingValue() {
        // I3 (controller ruling, overriding Task 5's original "full-replace"
        // choice): null useCost on an EDIT means UNCHANGED, not "reset to
        // 1" -- an edit that simply doesn't resend useCost must not silently
        // clobber a value a previous request set.
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.FLAT);
        feat.setUsesFlat(5);
        feat.setRegainAt(RegainAt.LONG_REST);
        Action action = new Action(30L, feat, ActionType.BONUS_ACTION, false, "Second Wind", null, null, null,
                null, null, new ArrayList<>());
        action.setName("Second Wind");
        action.setUseCost(2);
        feat.getActions().add(action);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));

        ActionRequestDTO request = actionRequest();
        // useCost left unset on purpose.

        assertThat(ops.editAction(root, 20L, 30L, request)).isNull();

        assertThat(action.getUseCost()).isEqualTo(2);
    }

    // --- spell effect useCost (ActionPassiveRules via FeatureTreeOperations.addEffect) ---

    private static Passive passiveOn(Feature feature) {
        Passive passive = new Passive(40L, feature, "Innate Casting", "desc", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        feature.getPassives().add(passive);
        return passive;
    }

    private static Spell globalSpell(long id) {
        Spell spell = new Spell();
        spell.setId(id);
        spell.setCampaignId(null);
        return spell;
    }

    @Test
    void spellEffectUseCostOnlyWithLimited() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        passiveOn(feat);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell(7L)));

        SpellEffectRequestDTO permanentWithUseCost = new SpellEffectRequestDTO();
        permanentWithUseCost.setEffectType(EffectType.SPELL);
        permanentWithUseCost.setSpellId(7L);
        permanentWithUseCost.setAccessType(SpellAccessType.PERMANENT);
        permanentWithUseCost.setUseCost(2);

        assertBadRequest(ops.addEffect(root, 20L, 40L, permanentWithUseCost),
                "maxUses, regainAt and useCost must be omitted when accessType is PERMANENT");
    }

    @Test
    void spellEffectUseCostAllowedWithLimited() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Passive passive = passiveOn(feat);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell(7L)));
        when(spellEffectRepository.save(any(SpellEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        SpellEffectRequestDTO limitedWithUseCost = new SpellEffectRequestDTO();
        limitedWithUseCost.setEffectType(EffectType.SPELL);
        limitedWithUseCost.setSpellId(7L);
        limitedWithUseCost.setAccessType(SpellAccessType.LIMITED);
        limitedWithUseCost.setMaxUses(3);
        limitedWithUseCost.setRegainAt(RegainAt.LONG_REST);
        limitedWithUseCost.setUseCost(2);

        assertThat(ops.addEffect(root, 20L, 40L, limitedWithUseCost)).isNull();

        assertThat(passive.getSpellEffects()).singleElement()
                .satisfies(e -> assertThat(e.getUseCost()).isEqualTo(2));
    }

    @Test
    void spellEffectEditOmittingUseCostPreservesExistingValue() {
        // I3: same UNCHANGED-on-null rule as the action edit path above,
        // applied to the spell-effect edit path (ActionPassiveRules.editEffect).
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Passive passive = passiveOn(feat);
        SpellEffect existing = new SpellEffect();
        existing.setId(50L);
        existing.setPassive(passive);
        existing.setSpell(globalSpell(7L));
        existing.setAccessType(SpellAccessType.LIMITED);
        existing.setMaxUses(3);
        existing.setRegainAt(RegainAt.LONG_REST);
        existing.setUseCost(2);
        passive.getSpellEffects().add(existing);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell(7L)));
        when(spellEffectRepository.save(any(SpellEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        SpellEffectRequestDTO edit = new SpellEffectRequestDTO();
        edit.setEffectType(EffectType.SPELL);
        edit.setSpellId(7L);
        edit.setAccessType(SpellAccessType.LIMITED);
        edit.setMaxUses(3);
        edit.setRegainAt(RegainAt.LONG_REST);
        // useCost left unset on purpose.

        assertThat(ops.editEffect(root, 20L, 40L, EffectType.SPELL, 50L, edit)).isNull();

        assertThat(existing.getUseCost()).isEqualTo(2);
    }

    // --- item actions reject useCost (ItemAbilityService) ---

    private static CatalogItem ring() {
        CatalogItem item = new CatalogItem(10L, "Ring of Embers", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        item.setCampaignId(1L);
        item.setAttunable(true);
        return item;
    }

    private void givenDmCampaign(long campaignId, long dmId) {
        User dm = new User(dmId, "DM", "dm@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(
                new Campaign(campaignId, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
    }

    @Test
    void itemActionsRejectUseCost() {
        long campaignId = 1L;
        long dmId = 99L;
        givenDmCampaign(campaignId, dmId);
        CatalogItem item = ring();
        when(catalogItemRepository.findById(item.getId())).thenReturn(Optional.of(item));

        ActionRequestDTO request = actionRequest();
        request.setUseCost(2);

        ResponseEntity<?> response = itemService.addAction(campaignId, dmId, item.getId(), request);

        assertBadRequest(response, "useCost is only allowed on feature actions");
    }
}

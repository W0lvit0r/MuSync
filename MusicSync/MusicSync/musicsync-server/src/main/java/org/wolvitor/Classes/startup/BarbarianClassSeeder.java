package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.ValueSource;

import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.Optional;

// Called from CampaignService.createCampaign for every newly created
// campaign -- see this plan's Task 7 design note for why this isn't a
// single ApplicationReadyEvent-time seed the way ConsentTopicSeeder is:
// Rage and its siblings are campaign content the DM may edit, so each
// campaign gets its own homebrew copy (the global Barbarian from
// GlobalClassSeeder carries no features yet). Idempotent per campaign (checked
// by the class replacing the global Barbarian, or by name when there is no
// global, not by "was this ever called") so a retried createCampaign call
// never produces two Barbarians for the same campaign -- including its
// Unarmored Defense Passive, seeded inside the same short-circuited block.
@Component
@RequiredArgsConstructor
public class BarbarianClassSeeder {

    private static final String BARBARIAN = "Barbarian";

    private final CharacterClassRepository characterClassRepository;
    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final PassiveRepository passiveRepository;
    private final ModificationEffectRepository modificationEffectRepository;

    public void seedForCampaign(Long campaignId) {
        // D1: a homebrew class may not use a global name, so the per-campaign
        // Barbarian (the one with Rage) is "Barbarian (Homebrew)" and
        // replaces the global Barbarian -- imports of "Barbarian" still link
        // to it (D8). Without a seeded global (e.g. an H2 test), keep the
        // plain name; GlobalClassSeeder renames it once the global appears.
        Optional<CharacterClass> global = characterClassRepository.findBySourceKey("barbarian");
        if (global.isPresent()
                && characterClassRepository.findByCampaignIdAndReplacesClass_Id(campaignId, global.get().getId()).isPresent()) {
            return;
        }
        String name = global.isPresent()
                ? ClassNames.homebrewName(BARBARIAN, n -> characterClassRepository.findInCampaignByNormalizedName(campaignId, n).isPresent())
                : BARBARIAN;
        if (global.isEmpty() && characterClassRepository.findInCampaignByNormalizedName(campaignId, ClassNames.normalize(BARBARIAN)).isPresent()) {
            return;
        }
        CharacterClass newBarbarian = new CharacterClass(null, campaignId, name, new ArrayList<>());
        newBarbarian.setCasterProgression(CasterProgression.NONE);
        global.ifPresent(g -> {
            newBarbarian.setReplacesClass(g);
            newBarbarian.setHitDie(g.getHitDie());
            newBarbarian.getMainAbilities().addAll(g.getMainAbilities());
        });
        CharacterClass barbarian = characterClassRepository.save(newBarbarian);

        Feature rageFeature = new Feature(null, barbarian, 1,
                "Rage",
                // A level 1-2 Barbarian gets 2 rages per long rest per the
                // PHB progression table; the schema has no notion of a
                // level-scaling formula, so this is a fixed reference value,
                // not the full progression. See the API contract's open items.
                2, RegainAt.LONG_REST, new ArrayList<>(), new ArrayList<>());
        rageFeature.setName("Rage");
        Feature rage = featureRepository.save(rageFeature);
        Action rageAction = new Action(null, rage, ActionType.BONUS_ACTION, false,
                "Rage", null, null, null, null, null, new ArrayList<>());
        rageAction.setName("Rage");
        actionRepository.save(rageAction);

        Feature unarmoredDefenseFeature = new Feature(null, barbarian, 1,
                "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>());
        unarmoredDefenseFeature.setName("Unarmored Defense");
        Feature unarmoredDefense = featureRepository.save(unarmoredDefenseFeature);
        Passive unarmoredDefensePassive = passiveRepository.save(new Passive(null, unarmoredDefense,
                "Unarmored Defense", "AC = 10 + DEX modifier + CON modifier while not wearing armor.",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        modificationEffectRepository.save(unarmoredDefenseEffect(unarmoredDefensePassive,
                ModificationType.SET_BASE, ValueSource.FLAT, 10, null, "Unarmored Defense"));
        modificationEffectRepository.save(unarmoredDefenseEffect(unarmoredDefensePassive,
                ModificationType.BONUS, ValueSource.ABILITY_MODIFIER, null, Ability.DEX, "Unarmored Defense (DEX)"));
        modificationEffectRepository.save(unarmoredDefenseEffect(unarmoredDefensePassive,
                ModificationType.BONUS, ValueSource.ABILITY_MODIFIER, null, Ability.CON, "Unarmored Defense (CON)"));

        // Deliberately no Passive on Danger Sense -- it needs advantage on a
        // Dexterity *saving throw*, but ConditionEffect's ADVANTAGE_AGAINST
        // mode covers conditions only (see MUSYNC-166's deferred scope).
        Feature dangerSenseFeature = new Feature(null, barbarian, 2,
                "Danger Sense", null, null, new ArrayList<>(), new ArrayList<>());
        dangerSenseFeature.setName("Danger Sense");
        featureRepository.save(dangerSenseFeature);
        Feature extraAttackFeature = new Feature(null, barbarian, 5,
                "Extra Attack", null, null, new ArrayList<>(), new ArrayList<>());
        extraAttackFeature.setName("Extra Attack");
        featureRepository.save(extraAttackFeature);
        // Deliberately no Passive on Fast Movement -- it needs a "not
        // wearing heavy armor" conditional gate, and conditional activation
        // isn't modeled at all yet (see MUSYNC-166's deferred scope).
        Feature fastMovementFeature = new Feature(null, barbarian, 5,
                "Fast Movement", null, null, new ArrayList<>(), new ArrayList<>());
        fastMovementFeature.setName("Fast Movement");
        featureRepository.save(fastMovementFeature);

        // Subclasses spec D15: new campaigns' Barbarian (Homebrew) gets its own
        // Primal Path, so it keeps inheriting the global Barbarian's subclasses.
        Feature primalPathFeature = new Feature(null, barbarian, 3,
                "At level 3 you choose your Primal Path.", null, null, new ArrayList<>(), new ArrayList<>());
        primalPathFeature.setName("Primal Path");
        primalPathFeature.setKind(FeatureKind.SUBCLASS_SELECTION);
        featureRepository.save(primalPathFeature);
    }

    private ModificationEffect unarmoredDefenseEffect(Passive passive, ModificationType type, ValueSource valueSource,
                                                        Integer flatValue, Ability sourceAbility, String label) {
        ModificationEffect effect = new ModificationEffect();
        effect.setPassive(passive);
        effect.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        effect.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        effect.setType(type);
        effect.setValueSource(valueSource);
        effect.setFlatValue(flatValue);
        effect.setSourceAbility(sourceAbility);
        effect.setLabel(label);
        return effect;
    }
}

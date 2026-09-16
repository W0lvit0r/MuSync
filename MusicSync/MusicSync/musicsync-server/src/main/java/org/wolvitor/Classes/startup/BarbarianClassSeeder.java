package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.RegainAt;

import java.util.ArrayList;

// Called from CampaignService.createCampaign for every newly created
// campaign -- see this plan's Task 7 design note for why this isn't a
// single ApplicationReadyEvent-time seed the way ConsentTopicSeeder is:
// CharacterClass is per-campaign, not global, so there's no one place to
// seed a single shared Barbarian at boot. Idempotent per campaign (checked
// by name, not by "was this ever called") so a retried createCampaign call
// never produces two Barbarians for the same campaign.
@Component
@RequiredArgsConstructor
public class BarbarianClassSeeder {

    private static final String BARBARIAN = "Barbarian";

    private final CharacterClassRepository characterClassRepository;
    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;

    public void seedForCampaign(Long campaignId) {
        if (characterClassRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, BARBARIAN)) {
            return;
        }

        CharacterClass barbarian = characterClassRepository.save(
                new CharacterClass(null, campaignId, BARBARIAN, new ArrayList<>()));

        Feature rage = featureRepository.save(new Feature(null, barbarian, 1,
                "Rage",
                // A level 1-2 Barbarian gets 2 rages per long rest per the
                // PHB progression table; the schema has no notion of a
                // level-scaling formula, so this is a fixed reference value,
                // not the full progression. See the API contract's open items.
                2, RegainAt.LONG_REST, new ArrayList<>(), new ArrayList<>()));
        actionRepository.save(new Action(null, rage, ActionType.BONUS_ACTION, false,
                "Rage", null, null, null, null, null, new ArrayList<>()));

        featureRepository.save(new Feature(null, barbarian, 1,
                "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>()));
        featureRepository.save(new Feature(null, barbarian, 2,
                "Danger Sense", null, null, new ArrayList<>(), new ArrayList<>()));
        featureRepository.save(new Feature(null, barbarian, 5,
                "Extra Attack", null, null, new ArrayList<>(), new ArrayList<>()));
        featureRepository.save(new Feature(null, barbarian, 5,
                "Fast Movement", null, null, new ArrayList<>(), new ArrayList<>()));
    }
}

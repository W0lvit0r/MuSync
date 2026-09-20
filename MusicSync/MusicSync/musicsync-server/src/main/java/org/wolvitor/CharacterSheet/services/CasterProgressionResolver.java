package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.enums.CasterProgression;

@Service
public class CasterProgressionResolver {

    // The SRD definition wins over the campaign class: it is seeded data
    // we control, where the campaign class is whatever a DM typed. A class
    // entry with neither -- or with a link whose progression was never set
    // -- is a non-caster, never a guess.
    public CasterProgression resolve(Class classEntry) {
        if (classEntry.getClassDefinition() != null
                && classEntry.getClassDefinition().getCasterProgression() != null) {
            return classEntry.getClassDefinition().getCasterProgression();
        }
        if (classEntry.getCampaignClass() != null
                && classEntry.getCampaignClass().getCasterProgression() != null) {
            return classEntry.getCampaignClass().getCasterProgression();
        }
        return CasterProgression.NONE;
    }
}

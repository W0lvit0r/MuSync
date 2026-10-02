package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;

import java.util.ArrayList;
import java.util.List;

// Each ModificationEffect / ProficiencyEffect of an active feature, paired
// with the ActiveFeature it came from (for LEVEL values and sourceFeature).
public final class PassiveEffects {

    public record Mod(ActiveFeature source, ModificationEffect effect) {
    }

    // A proficiency the character gains: from a ProficiencyEffect, or from a
    // pick of a proficiency choice (B9; `source` is then the choice itself).
    // `skill` is set for SKILL, `value` for every other category; a null
    // level means FULL.
    public record Grant(ActiveFeature source, ProficiencyCategory category, String value,
                        SkillDefinition skill, ProficencyLevel level) {
    }

    private final List<Mod> modifications;
    private final List<Grant> grants;

    private PassiveEffects(List<Mod> modifications, List<Grant> grants) {
        this.modifications = modifications;
        this.grants = grants;
    }

    // `pickGrants` (ActiveFeatureResolver.pickGrants) follow the effect grants.
    public static PassiveEffects of(List<ActiveFeature> active, List<Grant> pickGrants) {
        List<Mod> mods = new ArrayList<>();
        List<Grant> grants = new ArrayList<>();
        for (ActiveFeature source : active) {
            if (source.feature().getPassives() == null) continue;
            for (Passive passive : source.feature().getPassives()) {
                if (passive.getModificationEffects() != null) {
                    passive.getModificationEffects().forEach(e -> mods.add(new Mod(source, e)));
                }
                if (passive.getProficiencyEffects() != null) {
                    // D8: a firstClassOnly grant of a non-first class is dropped here.
                    passive.getProficiencyEffects().stream()
                            .filter(e -> !e.isFirstClassOnly() || source.fromFirstClass())
                            .forEach(e -> grants.add(new Grant(source, e.getCategory(), e.getValue(),
                                    e.getSkillDefinition(), e.getLevel())));
                }
            }
        }
        grants.addAll(pickGrants);
        return new PassiveEffects(List.copyOf(mods), List.copyOf(grants));
    }

    public List<Mod> modifications() {
        return modifications;
    }

    public List<Grant> grants() {
        return grants;
    }
}

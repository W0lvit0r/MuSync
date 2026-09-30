package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;

import java.util.ArrayList;
import java.util.List;

// Each ModificationEffect / ProficiencyEffect of an active feature, paired
// with the ActiveFeature it came from (for LEVEL values and sourceFeature).
public final class PassiveEffects {

    public record Mod(ActiveFeature source, ModificationEffect effect) {
    }

    public record Grant(ActiveFeature source, ProficiencyEffect effect) {
    }

    private final List<Mod> modifications;
    private final List<Grant> grants;

    private PassiveEffects(List<Mod> modifications, List<Grant> grants) {
        this.modifications = modifications;
        this.grants = grants;
    }

    public static PassiveEffects of(List<ActiveFeature> active) {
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
                            .forEach(e -> grants.add(new Grant(source, e)));
                }
            }
        }
        return new PassiveEffects(List.copyOf(mods), List.copyOf(grants));
    }

    public List<Mod> modifications() {
        return modifications;
    }

    public List<Grant> grants() {
        return grants;
    }
}

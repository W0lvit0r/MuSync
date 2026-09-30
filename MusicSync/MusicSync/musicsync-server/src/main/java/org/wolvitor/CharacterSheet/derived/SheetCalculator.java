package org.wolvitor.CharacterSheet.derived;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Modifications.engine.ModificationCalculator;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Derived-sheet-values: computes the sheet's derived values at read time from
// the character's stored inputs plus the passives of its active features.
@Service
public class SheetCalculator {

    public DerivedSheet derive(Character character) {
        return new Run(SheetContext.of(character)).derive();
    }

    // One derivation. Order matters: PB first (A3: a PB passive may not use
    // PROFICIENCY_BONUS as its value), then ability scores, then everything
    // that reads them.
    private static final class Run {
        private final SheetContext ctx;
        private final Character c;
        private int pb;
        private Map<Ability, Derived> scores;

        Run(SheetContext ctx) {
            this.ctx = ctx;
            this.c = ctx.character();
        }

        DerivedSheet derive() {
            Derived proficiencyBonus = value(AdjustableValue.PROFICIENCY_BONUS,
                    2 + Math.floorDiv(ctx.totalLevel() - 1, 4));
            pb = proficiencyBonus.value();

            scores = new EnumMap<>(Ability.class);
            for (Ability a : Ability.values()) {
                Integer raw = storedScore(a);
                if (raw != null) scores.put(a, value(scoreSlot(a), raw));
            }

            Map<Ability, Derived> saves = new EnumMap<>(Ability.class);
            Map<Ability, Boolean> saveProficient = new EnumMap<>(Ability.class);
            for (Ability a : Ability.values()) {
                boolean proficient = saveProficient(a);
                saveProficient.put(a, proficient);
                Integer mod = mod(a);
                if (mod != null) saves.put(a, savingThrow(a, mod + (proficient ? pb : 0)));
            }

            Map<CharacterSkill, Derived> skills = new IdentityHashMap<>();
            Map<CharacterSkill, ProficencyLevel> skillProficiency = new IdentityHashMap<>();
            if (c.getSkills() != null) {
                for (CharacterSkill skill : c.getSkills()) {
                    ProficencyLevel level = skillLevel(skill);
                    skillProficiency.put(skill, level);
                    Integer mod = mod(governingAbility(skill));
                    if (mod != null) {
                        skills.put(skill, skill(skill, mod + CharacterMath.proficiencyScaledBonus(level, pb)));
                    }
                }
            }

            Integer dex = mod(Ability.DEX);
            Derived initiative = dex == null ? null : value(AdjustableValue.INITIATIVE, dex);
            // A2: unarmored base; Unarmored Defense's SET_BASE replaces it.
            Derived armorClass = dex == null ? null : value(AdjustableValue.ARMOR_CLASS, 10 + dex);

            return new DerivedSheet(scores, proficiencyBonus, saves, saveProficient,
                    skills, skillProficiency, initiative, armorClass);
        }

        // A stored-slot value: stored MANUAL rows + active passives on that slot.
        private Derived value(AdjustableValue slot, int base) {
            List<Modification> mods = new ArrayList<>();
            c.getValueModifications().stream().filter(m -> m.getSlot() == slot).forEach(mods::add);
            ctx.passives().modifications().stream()
                    .filter(m -> m.effect().getTargetType() == ModificationTargetType.ADJUSTABLE_VALUE
                            && m.effect().getAdjustableValue() == slot)
                    .filter(m -> slot != AdjustableValue.PROFICIENCY_BONUS
                            || m.effect().getValueSource() != ValueSource.PROFICIENCY_BONUS)
                    .map(this::toModification)
                    .forEach(mods::add);
            return resolved(base, mods);
        }

        private Derived savingThrow(Ability ability, int base) {
            List<Modification> mods = new ArrayList<>();
            c.getSavingThrowModifications().stream().filter(m -> m.getAbility() == ability).forEach(mods::add);
            ctx.passives().modifications().stream()
                    .filter(m -> m.effect().getTargetType() == ModificationTargetType.SAVING_THROW
                            && m.effect().getSavingThrowAbility() == ability)
                    .map(this::toModification)
                    .forEach(mods::add);
            return resolved(base, mods);
        }

        private Derived skill(CharacterSkill skill, int base) {
            List<Modification> mods = new ArrayList<>();
            if (skill.getModifications() != null) mods.addAll(skill.getModifications());
            ctx.passives().modifications().stream()
                    .filter(m -> m.effect().getTargetType() == ModificationTargetType.SKILL
                            && sameSkill(m.effect().getSkillDefinition(), skill.getSkillDefinition()))
                    .map(this::toModification)
                    .forEach(mods::add);
            return resolved(base, mods);
        }

        private static Derived resolved(int base, List<Modification> mods) {
            return new Derived(ModificationCalculator.resolve(base, mods), List.copyOf(mods));
        }

        // A1: stored flag OR the first class's saving throws (D8).
        private boolean saveProficient(Ability a) {
            if (storedSaveFlag(a)) return true;
            if (ctx.firstClass() == null) return false;
            CharacterClass linked = ctx.firstClass().getLinkedClass();
            return linked != null && linked.getSavingThrowProficiencies() != null
                    && linked.getSavingThrowProficiencies().contains(a);
        }

        // A1: the stored level and every SKILL grant for it -- highest wins
        // (NONE < HALF < FULL < EXPERTISE, the enum's order).
        private ProficencyLevel skillLevel(CharacterSkill skill) {
            ProficencyLevel level = skill.getProficiency() == null ? ProficencyLevel.NONE : skill.getProficiency();
            for (PassiveEffects.Grant grant : ctx.passives().grants()) {
                if (grant.effect().getCategory() != ProficiencyCategory.SKILL
                        || !sameSkill(grant.effect().getSkillDefinition(), skill.getSkillDefinition())) {
                    continue;
                }
                ProficencyLevel granted = grant.effect().getLevel() == null
                        ? ProficencyLevel.FULL : grant.effect().getLevel();
                if (granted.ordinal() > level.ordinal()) level = granted;
            }
            return level;
        }

        private static Ability governingAbility(CharacterSkill skill) {
            if (skill.getGoverningAbility() != null) return skill.getGoverningAbility();
            return skill.getSkillDefinition() == null ? null : skill.getSkillDefinition().getMainAbility();
        }

        // Controller ruling: ids when both are persisted, identity otherwise.
        private static boolean sameSkill(SkillDefinition a, SkillDefinition b) {
            if (a == null || b == null) return false;
            if (a.getId() != null && b.getId() != null) return Objects.equals(a.getId(), b.getId());
            return a == b;
        }

        // Modifier of the RESOLVED score; null if the score is missing.
        private Integer mod(Ability a) {
            if (a == null) return null;
            Derived score = scores.get(a);
            return score == null ? null : CharacterMath.abilityModifier(score.value());
        }

        // A5.
        private Modification toModification(PassiveEffects.Mod mod) {
            ModificationEffect e = mod.effect();
            // A null source (never valid per ActionPassiveRules) contributes 0 rather than crashing the read.
            int amount = e.getValueSource() == null ? 0 : switch (e.getValueSource()) {
                case FLAT -> e.getFlatValue() == null ? 0 : e.getFlatValue();
                case ABILITY_MODIFIER -> {
                    Integer raw = e.getSourceAbility() == null ? null : storedScore(e.getSourceAbility());
                    yield raw == null ? 0 : CharacterMath.abilityModifier(raw);
                }
                case PROFICIENCY_BONUS -> pb;
                case LEVEL -> mod.source().levelBasis();
            };
            Modification m = new Modification();
            m.setType(e.getType());
            m.setOrigin(ModificationOrigin.PASSIVE);
            m.setValue(amount);
            m.setLabel(e.getLabel());
            m.setSourceFeature(mod.source().feature());
            return m;
        }

        private Integer storedScore(Ability a) {
            return switch (a) {
                case STR -> c.getStrength();
                case DEX -> c.getDexterity();
                case CON -> c.getConstitution();
                case INT -> c.getIntelligence();
                case WIS -> c.getWisdom();
                case CHA -> c.getCharisma();
            };
        }

        private boolean storedSaveFlag(Ability a) {
            return switch (a) {
                case STR -> c.isSavingThrowStrengthProficient();
                case DEX -> c.isSavingThrowDexterityProficient();
                case CON -> c.isSavingThrowConstitutionProficient();
                case INT -> c.isSavingThrowIntelligenceProficient();
                case WIS -> c.isSavingThrowWisdomProficient();
                case CHA -> c.isSavingThrowCharismaProficient();
            };
        }

        private static AdjustableValue scoreSlot(Ability a) {
            return switch (a) {
                case STR -> AdjustableValue.STRENGTH;
                case DEX -> AdjustableValue.DEXTERITY;
                case CON -> AdjustableValue.CONSTITUTION;
                case INT -> AdjustableValue.INTELLIGENCE;
                case WIS -> AdjustableValue.WISDOM;
                case CHA -> AdjustableValue.CHARISMA;
            };
        }
    }
}

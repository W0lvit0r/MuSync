package org.wolvitor.CharacterSheet.derived;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.services.ImportAdjustmentService;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Modifications.engine.ModificationCalculator;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

// Derived-sheet-values: computes the sheet's derived values at read time from
// the character's stored inputs plus the passives of its active features.
@Service
public class SheetCalculator {

    // B2a D3/P4: increases raise a score to at most 20; what the cap removes
    // shows as one breakdown line with this label.
    static final String CAP_LABEL = "Maximum 20";
    public static final int SCORE_CAP = 20;

    public DerivedSheet derive(Character character) {
        return new Run(SheetContext.of(character)).derive();
    }

    // B2b F6: the sheet without that feat row's effects (prerequisite checks).
    public DerivedSheet deriveWithout(Character character, CharacterFeat excluded) {
        return new Run(SheetContext.of(character, excluded)).derive();
    }

    // The breakdown line of the cap: the one transient modification without a source feature.
    public static boolean isCapLine(Modification m) {
        return m.getOrigin() == ModificationOrigin.PASSIVE && m.getSourceFeature() == null
                && CAP_LABEL.equals(m.getLabel());
    }

    // One derivation. Order matters: PB first (A3: a PB passive may not use
    // PROFICIENCY_BONUS as its value), then ability scores, then everything
    // that reads them.
    private static final class Run {
        private final SheetContext ctx;
        private final Character c;
        private int pb;
        private Map<Ability, Derived> scores;
        // B2a P2: false while PB and the scores themselves are derived.
        private boolean scoresReady;

        Run(SheetContext ctx) {
            this.ctx = ctx;
            this.c = ctx.character();
        }

        DerivedSheet derive() {
            Derived proficiencyBonus = value(AdjustableValue.PROFICIENCY_BONUS,
                    2 + Math.floorDiv(Math.max(1, ctx.totalLevel()) - 1, 4));
            pb = proficiencyBonus.value();

            scores = new EnumMap<>(Ability.class);
            for (Ability a : Ability.values()) {
                Integer raw = storedScore(a);
                if (raw != null) scores.put(a, score(a, raw));
            }
            scoresReady = true;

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

            Derived maxHp = mod(Ability.CON) == null ? null : value(AdjustableValue.MAX_HP, hpBase());

            Derived passivePerception = passive(AdjustableValue.PASSIVE_PERCEPTION, "Perception", Ability.WIS, skills);
            Derived passiveInsight = passive(AdjustableValue.PASSIVE_INSIGHT, "Insight", Ability.WIS, skills);
            Derived passiveInvestigation = passive(AdjustableValue.PASSIVE_INVESTIGATION, "Investigation",
                    Ability.INT, skills);

            SizeEnum size = size();
            Integer capacity = null;
            Integer pushDragLift = null;
            Derived str = scores.get(Ability.STR);
            if (str != null) {
                capacity = sizeScaled(str.value() * 15, size);
                pushDragLift = sizeScaled(str.value() * 30, size);
            }

            Set<ArmorProficiency> armor = EnumSet.noneOf(ArmorProficiency.class);
            Set<WeaponProficiency> weapons = EnumSet.noneOf(WeaponProficiency.class);
            Set<ToolProficiency> tools = EnumSet.noneOf(ToolProficiency.class);
            Set<Language> languages = EnumSet.noneOf(Language.class);
            if (c.getArmorProficiencies() != null) armor.addAll(c.getArmorProficiencies());
            if (c.getWeaponProficiencies() != null) weapons.addAll(c.getWeaponProficiencies());
            if (c.getToolProficiencies() != null) tools.addAll(c.getToolProficiencies());
            if (c.getLanguages() != null) languages.addAll(c.getLanguages());
            for (PassiveEffects.Grant grant : ctx.passives().grants()) {
                // SKILL grants were consumed above; the rest carry an enum constant name.
                if (grant.category() == null || grant.category() == ProficiencyCategory.SKILL
                        || grant.value() == null) {
                    continue;
                }
                // Read path: an unknown value must never throw (a 500 for every linked character).
                if (!FeatPrerequisites.isProficiency(grant.category(), grant.value())) {
                    continue;
                }
                switch (grant.category()) {
                    case ARMOR -> armor.add(ArmorProficiency.valueOf(grant.value()));
                    case WEAPON -> weapons.add(WeaponProficiency.valueOf(grant.value()));
                    case TOOL -> tools.add(ToolProficiency.valueOf(grant.value()));
                    case LANGUAGE -> languages.add(Language.valueOf(grant.value()));
                    case SKILL -> { }
                }
            }

            return new DerivedSheet(scores, proficiencyBonus, saves, saveProficient,
                    skills, skillProficiency, initiative, armorClass, maxHp,
                    passivePerception, passiveInsight, passiveInvestigation,
                    movement(SpeedType.class, ModificationTargetType.SPEED,
                            c.getSpeeds(), SpeedEntry::getType, SpeedEntry::getBaseValue, SpeedEntry::getModifications,
                            ModificationEffect::getSpeedType),
                    movement(SenseType.class, ModificationTargetType.SENSE,
                            c.getSenses(), SenseEntry::getType, SenseEntry::getBaseValue, SenseEntry::getModifications,
                            ModificationEffect::getSenseType),
                    size, capacity, pushDragLift,
                    armor, weapons, tools, languages);
        }

        // D7: fixed average per level (the first class's level 1 is a full die) plus CON per level.
        private int hpBase() {
            int base = 0;
            for (Class entry : ctx.entries()) {
                CharacterClass linked = entry.getLinkedClass();
                if (entry.getLevel() == null || entry.getLevel() <= 0 || linked == null
                        || linked.getHitDie() == null) {
                    continue;
                }
                int sides = linked.getHitDie().getSides();
                int avg = sides / 2 + 1;
                base += entry == ctx.firstClass() ? sides + (entry.getLevel() - 1) * avg : entry.getLevel() * avg;
            }
            return base + mod(Ability.CON) * ctx.totalLevel();
        }

        // 10 + the named skill's derived value, else the ability modifier; null when neither exists.
        private Derived passive(AdjustableValue slot, String skillName, Ability fallback,
                                Map<CharacterSkill, Derived> skills) {
            Integer skillValue = null;
            if (c.getSkills() != null) {
                for (CharacterSkill skill : c.getSkills()) {
                    if (skill.getSkillDefinition() != null
                            && skillName.equalsIgnoreCase(skill.getSkillDefinition().getName())
                            && skills.containsKey(skill)) {
                        skillValue = skills.get(skill).value();
                        break;
                    }
                }
            }
            if (skillValue == null) skillValue = mod(fallback);
            return skillValue == null ? null : value(slot, 10 + skillValue);
        }

        // Speeds and senses share one shape: stored entry types + passive types, in enum order.
        private <T extends Enum<T>, E> List<DerivedEntry<T>> movement(
                java.lang.Class<T> typeClass, ModificationTargetType target, List<E> stored,
                Function<E, T> typeOf, Function<E, Integer> baseOf,
                Function<E, ? extends List<? extends Modification>> modsOf,
                Function<ModificationEffect, T> effectType) {
            List<E> entries = stored == null ? List.of() : stored;
            Set<T> types = EnumSet.noneOf(typeClass);
            entries.stream().map(typeOf).filter(Objects::nonNull).forEach(types::add);
            ctx.passives().modifications().stream()
                    .filter(m -> m.effect().getTargetType() == target && effectType.apply(m.effect()) != null)
                    .forEach(m -> types.add(effectType.apply(m.effect())));
            List<DerivedEntry<T>> out = new ArrayList<>();
            for (T type : types) {
                Integer base = null;
                List<Modification> mods = new ArrayList<>();
                for (E entry : entries) {
                    if (typeOf.apply(entry) != type) continue;
                    if (base == null) base = baseOf.apply(entry);
                    List<? extends Modification> own = modsOf.apply(entry);
                    if (own != null) mods.addAll(own);
                }
                ctx.passives().modifications().stream()
                        .filter(m -> m.effect().getTargetType() == target && effectType.apply(m.effect()) == type)
                        .map(this::toModification)
                        .forEach(mods::add);
                out.add(new DerivedEntry<>(type, resolved(base == null ? 0 : base, mods)));
            }
            return out;
        }

        // Stored size, else the species' only size, else unknown.
        private SizeEnum size() {
            if (c.getSize() != null) return c.getSize();
            Species species = c.getLinkedSpecies();
            if (species != null && species.getSizes() != null && species.getSizes().size() == 1) {
                return species.getSizes().iterator().next();
            }
            return null;
        }

        // A4: Tiny halves, Large doubles, Huge x4, Gargantuan x8; an unknown size counts as Medium.
        private static int sizeScaled(int amount, SizeEnum size) {
            if (size == null) return amount;
            return switch (size) {
                case TINY -> Math.floorDiv(amount, 2);
                case SMALL, MEDIUM -> amount;
                case LARGE -> amount * 2;
                case HUGE -> amount * 4;
                case GARGANTUAN -> amount * 8;
            };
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

        // B2a D2-D4: the transient increases -- passive effects on the slot, ability
        // picks, feat "+1" picks -- raise the score to at most 20. The stored
        // "Imported adjustment" row of the slot counts inside that capped sum
        // (final-review ruling: it offsets increases the PDF's final score already
        // holds, so a later pick still has room up to 20); every other stored row
        // (the player's manual ones) stays outside the cap.
        private Derived score(Ability ability, int base) {
            AdjustableValue slot = AdjustableValue.ofScore(ability);
            List<Modification> mods = new ArrayList<>();
            c.getValueModifications().stream().filter(m -> m.getSlot() == slot).forEach(mods::add);
            List<Modification> capped = new ArrayList<>();
            mods.stream().filter(ImportAdjustmentService::isAdjustment).forEach(capped::add);
            List<Modification> increases = new ArrayList<>();
            ctx.passives().modifications().stream()
                    .filter(m -> m.effect().getTargetType() == ModificationTargetType.ADJUSTABLE_VALUE
                            && m.effect().getAdjustableValue() == slot)
                    .map(m -> named(toModification(m), m.source().sourceName()))
                    .forEach(increases::add);
            ctx.passives().increases().stream()
                    .filter(i -> i.ability() == ability)
                    .map(i -> named(toModification(i), i.source().sourceName()))
                    .forEach(increases::add);
            mods.addAll(increases);
            capped.addAll(increases);
            int cut = capCut(base, mods, capped);
            if (cut > 0) {
                mods.add(transientBonus(-cut, CAP_LABEL, null));
            }
            return resolved(base, mods);
        }

        // P3/P4: how much of the capped sum (increases plus import adjustment) the
        // cap removes. Nothing with an OVERRIDE or when the sum is not a raise.
        private static int capCut(int base, List<Modification> all, List<Modification> capped) {
            if (all.stream().anyMatch(m -> m.getType() == ModificationType.OVERRIDE)) {
                return 0;
            }
            int effectiveBase = all.stream().filter(m -> m.getType() == ModificationType.SET_BASE)
                    .mapToInt(Modification::getValue).max().orElse(base);
            int sum = capped.stream().filter(m -> m.getType() == ModificationType.BONUS)
                    .mapToInt(Modification::getValue).sum();
            if (sum <= 0) {
                return 0;
            }
            int limited = effectiveBase >= SCORE_CAP ? effectiveBase : Math.min(SCORE_CAP, effectiveBase + sum);
            return effectiveBase + sum - limited;
        }

        // D4: a score's breakdown names where an increase comes from --
        // "Hill Dwarf: Ability Score Increase", or just "Resilient" when the
        // label is the source's own name.
        private static Modification named(Modification m, String sourceName) {
            String label = m.getLabel();
            if (sourceName != null && !sourceName.isBlank()) {
                m.setLabel(label == null || label.isBlank() || label.equals(sourceName)
                        ? sourceName : sourceName + ": " + label);
            }
            return m;
        }

        private static Modification toModification(PassiveEffects.Increase increase) {
            return transientBonus(increase.amount(), increase.label(), increase.source().feature());
        }

        private static Modification transientBonus(int value, String label, Feature source) {
            Modification m = new Modification();
            m.setType(ModificationType.BONUS);
            m.setOrigin(ModificationOrigin.PASSIVE);
            m.setValue(value);
            m.setLabel(label);
            m.setSourceFeature(source);
            return m;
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

        // A1: stored flag OR the first class's saving throws (D8) OR a feat's
        // flagged ability pick (B2b F8).
        private boolean saveProficient(Ability a) {
            if (storedSaveFlag(a) || ctx.passives().saveProficiencies().contains(a)) return true;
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
                if (grant.category() != ProficiencyCategory.SKILL
                        || !sameSkill(grant.skill(), skill.getSkillDefinition())) {
                    continue;
                }
                ProficencyLevel granted = grant.level() == null ? ProficencyLevel.FULL : grant.level();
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
                    Ability source = e.getSourceAbility();
                    // B2a P1/P2: the derived score; while the scores themselves
                    // are derived, only stored scores exist.
                    Integer score = source == null ? null : scoresReady ? derivedScore(source) : storedScore(source);
                    yield score == null ? 0 : CharacterMath.abilityModifier(score);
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

        private Integer derivedScore(Ability a) {
            Derived score = scores.get(a);
            return score == null ? null : score.value();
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
    }
}

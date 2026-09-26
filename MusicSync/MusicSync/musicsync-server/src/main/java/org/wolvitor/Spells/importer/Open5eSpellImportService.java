package org.wolvitor.Spells.importer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Dev tool for snapshot/seed generation; no HTTP route since the seeder
// replaced it (owner ruling 2026-09-26). importSrdSpells() and the whole
// live-fetch-and-save path stay reachable only from a developer's own
// harness (or a future one-off migration script) -- SrdSpellSeeder /
// SrdSpellSeedApplier now own the actual boot-time upsert against the
// committed seed/srd-spells.json snapshot. parseToNewSpell (and the static
// toSpell/toMechanics/toUpcastRows it composes) also remains the sole
// entry point SeedFileGenerator (test scope) uses to regenerate that
// snapshot from a fresh Open5e pull.
@Service
@RequiredArgsConstructor
@Slf4j
public class Open5eSpellImportService {

    private final Open5eSpellClient open5eSpellClient;
    private final SpellRepository spellRepository;

    // Public, static composing entry point for the offline seed generator
    // (SeedFileGenerator, test scope, package org.wolvitor.Spells.seedgen)
    // -- reuses every one of toSpell's parsing rules without duplicating
    // them. Not called anywhere in the live import path itself.
    public static Spell parseToNewSpell(Open5eSpellDTO raw) {
        return toSpell(raw);
    }

    public ResponseEntity<?> importSrdSpells() {
        List<Open5eSpellDTO> fetched = open5eSpellClient.fetchAllSrdSpells();

        int imported = 0;
        int enriched = 0;
        int skipped = 0;
        int failed = 0;
        for (Open5eSpellDTO raw : fetched) {
            // One malformed record out of ~300 must not abort the whole run:
            // the import is idempotent, so the operator can fix the outlier
            // (or ignore it) and re-run without duplicating anything.
            try {
                Optional<Spell> existingGlobal =
                        spellRepository.findByCampaignIdIsNullAndNameIgnoreCase(raw.getName());
                if (existingGlobal.isPresent()) {
                    Spell existing = existingGlobal.get();
                    if (isPristineMechanics(existing)) {
                        // Backfill mechanics only -- every other field (name,
                        // description, level, school, ...) is left exactly as
                        // it is, and neither toMechanics nor toUpcastRows
                        // ever touches them.
                        spellRepository.save(toUpcastRows(raw, toMechanics(raw, existing)));
                        enriched++;
                    } else {
                        // Already has mechanics, either from a previous
                        // import or from hand curation -- leave it alone so
                        // a re-import never clobbers curated data.
                        skipped++;
                    }
                    continue;
                }
                spellRepository.save(toSpell(raw));
                imported++;
            } catch (Exception e) {
                failed++;
                log.warn("Failed to import spell '{}': {}", raw.getName(), e.getMessage());
            }
        }

        log.info("Open5e SRD spell import finished: {} imported, {} enriched, {} skipped, {} failed, {} fetched",
                imported, enriched, skipped, failed, fetched.size());
        return ResponseEntity.ok(Map.of("imported", imported, "enriched", enriched, "skipped", skipped,
                "failed", failed, "total", fetched.size()));
    }

    // A spell counts as pristine only if none of its mechanics fields have
    // ever been populated -- by a previous import or by hand curation. Any
    // one of them being set means some import or curation pass already ran,
    // so the backfill must not touch it. Upcast rows count too: a DM can
    // hand-author an upcast table on a spell with no attack roll, save or
    // damage rows (a utility spell whose duration/area scales with slot
    // level), and treating that spell as pristine would let toUpcastRows
    // rebuild -- or wipe -- the curated table from the Open5e payload.
    private static boolean isPristineMechanics(Spell spell) {
        return !spell.isAttackRoll()
                && spell.getSaveAbility() == null
                && spell.getDamages().isEmpty()
                && spell.getUpcastRows().isEmpty();
    }

    // Static: uses no instance state, so it composes cleanly into the
    // public parseToNewSpell entry point below (SeedFileGenerator, a
    // different package, needs a public call site -- this keeps that one
    // method as the sole addition rather than widening every private
    // parsing piece).
    static Spell toSpell(Open5eSpellDTO raw) {
        // SpellSchool.valueOf below would NPE rather than fail cleanly; this
        // throws instead, caught by importSrdSpells' per-item try/catch.
        if (raw.getSchool() == null || raw.getSchool().getName() == null) {
            throw new IllegalArgumentException("spell '" + raw.getName() + "' has no school");
        }

        Open5eSpellRangeDurationParser.ParsedDuration duration =
                Open5eSpellRangeDurationParser.parseDuration(raw.getDuration());
        Open5eSpellRangeDurationParser.ParsedCastingTime castingTime =
                Open5eSpellRangeDurationParser.parseCastingTime(raw.getCastingTime());
        RangeType rangeType = Open5eSpellRangeDurationParser.parseRangeType(raw.getRangeText());
        AreaOfEffectShape shape = Open5eSpellRangeDurationParser.parseShape(raw.getShapeType());

        Spell spell = new Spell();
        spell.setCampaignId(null);
        spell.setName(raw.getName());
        spell.setLevel(raw.getLevel());
        spell.setSchool(SpellSchool.valueOf(raw.getSchool().getName().toUpperCase(Locale.ROOT)));
        spell.setCastingTime(castingTime.unit());
        spell.setCastingTimeAmount(castingTime.amount());
        spell.setRangeType(rangeType);
        spell.setRangeFeet(rangeType == RangeType.RANGED ? raw.getRange() : null);
        spell.setAreaOfEffectShape(shape);
        spell.setAreaOfEffectSize(shape == AreaOfEffectShape.NONE ? null : raw.getShapeSize());
        spell.setAreaOfEffectSize2(null);
        spell.setVerbalComponent(raw.isVerbal());
        spell.setSomaticComponent(raw.isSomatic());
        spell.setMaterialComponent(raw.isMaterial());
        spell.setMaterialDescription(blankToNull(raw.getMaterialSpecified()));
        spell.setConcentration(raw.isConcentration());
        spell.setRitual(raw.isRitual());
        spell.setDuration(duration.amount());
        spell.setDurationUnit(duration.unit());
        spell.setDescription(raw.getDesc());
        spell.setHigherLevelDescription(blankToNull(raw.getHigherLevel()));
        return toUpcastRows(raw, toMechanics(raw, spell));
    }

    // Package-private and static so the mapping is testable without
    // standing up the HTTP client. Mutates and returns `target` so a
    // re-import updates the existing row in place.
    static Spell toMechanics(Open5eSpellDTO source, Spell target) {
        target.setAttackRoll(source.isAttackRoll());
        target.setSaveAbility(toAbility(source.getSavingThrowAbility()));

        // Cleared, not appended to: orphanRemoval deletes the old rows,
        // and a re-import must not accumulate duplicates.
        target.getDamages().clear();

        Optional<Open5eDamageRollParser.ParsedDamageRoll> parsed =
                Open5eDamageRollParser.parse(source.getDamageRoll());
        if (parsed.isEmpty() || source.getDamageTypes() == null) {
            return target;
        }

        // One row per spell, not one per listed type. Forbiddance and Glyph
        // of Warding are the only two SRD spells with more than one entry in
        // damage_types, and in both the array means "choose one, at cast
        // time" -- Glyph of Warding's own text: "5d8 acid, cold, fire,
        // lightning, or thunder damage ... your choice when you create the
        // glyph". One row per type would turn that single 5d8 roll into
        // 25d8. The other options aren't lost: Spell.description is
        // imported verbatim and states them in the spell's own words.
        //
        // "First" means first *recognised* type, not literally index 0: an
        // unrecognised leading entry (typo, homebrew addition upstream, a
        // type Open5e added after DamageTypes was last updated) should not
        // leave an otherwise-good spell with zero damage when a later entry
        // in the same array is perfectly usable.
        for (String rawType : source.getDamageTypes()) {
            DamageTypes damageType = toDamageType(rawType);
            if (damageType == null) {
                continue;
            }
            Damage damage = new Damage();
            damage.setSpell(target);
            damage.setAmount(parsed.get().amount());
            damage.setDie(parsed.get().die());
            damage.setBaseDamage(parsed.get().flatDamage());
            damage.setDamageType(damageType);
            target.getDamages().add(damage);
            break;
        }
        return target;
    }

    private static final Pattern UPCAST_TYPE = Pattern.compile("^(?:slot_level|player_level)_(\\d+)$");

    // "slot_level_N" and "player_level_N" both become upcast rows keyed by
    // N -- a slot level for a levelled spell, a character level for a
    // cantrip. The owning spell's own level says which, so no flag is
    // needed here. "default" carries no values and "ritual" is a separate
    // mechanic; both are skipped.
    //
    // Package-private and static, like toMechanics, so the mapping is
    // testable without standing up the HTTP client. Mutates and returns
    // `target` so a re-import updates the existing rows in place.
    static Spell toUpcastRows(Open5eSpellDTO source, Spell target) {
        // Cleared, not appended to: orphanRemoval deletes the old rows, and
        // a re-import (or a second call within the same import) must not
        // accumulate duplicates.
        target.getUpcastRows().clear();
        if (source.getCastingOptions() == null) {
            return target;
        }

        for (Open5eCastingOptionDTO option : source.getCastingOptions()) {
            if (option.getType() == null) {
                continue;
            }
            Matcher matcher = UPCAST_TYPE.matcher(option.getType());
            if (!matcher.matches()) {
                continue;
            }

            SpellUpcastRow row = new SpellUpcastRow();
            row.setSpell(target);
            row.setLevel(Integer.parseInt(matcher.group(1)));
            // A field Open5e does not mention for this option must land as
            // null, not 0 and not a copy of the base spell's value -- null
            // means "unchanged" to the carry-forward resolver, and copying
            // the base value would look identical today but diverge the
            // moment the base spell is edited.
            Open5eDamageRollParser.parse(option.getDamageRoll()).ifPresent(parsed -> {
                row.setDieAmount(parsed.amount());
                row.setDieType(parsed.die());
                row.setFlatDamage(parsed.flatDamage());
            });
            row.setTargetCount(option.getTargetCount());
            row.setAreaSize(option.getShapeSize());
            row.setConcentration(option.getConcentration());
            // tryParseDuration, not parseDuration: a blank duration ("this
            // option doesn't change duration") and an unrecognized one
            // ("special" -- Astral Projection's own casting options use
            // this) must both leave the row's columns null, not fall back
            // to parseDuration's "0 instantaneous", which is a real value
            // the base spell path needs but an upcast row must not guess.
            // Mirrors how the damage roll above is consumed.
            Open5eSpellRangeDurationParser.tryParseDuration(option.getDuration()).ifPresent(parsedDuration -> {
                row.setDuration(parsedDuration.amount());
                row.setDurationUnit(parsedDuration.unit());
            });

            // Open5e emits options that change nothing (Acid Splash's
            // player_level_2..4 all carry an empty damage_roll). An
            // all-null row is indistinguishable from a real change to the
            // resolver, so it is dropped rather than stored.
            if (changesNothing(row)) {
                continue;
            }
            target.getUpcastRows().add(row);
        }
        return target;
    }

    private static boolean changesNothing(SpellUpcastRow row) {
        return row.getDieAmount() == null
                && row.getDieType() == null
                && row.getFlatDamage() == null
                && row.getQuantityOfCasts() == null
                && row.getTargetCount() == null
                && row.getDuration() == null
                && row.getDurationUnit() == null
                && row.getAreaSize() == null
                && row.getConcentration() == null;
    }

    private static Ability toAbility(String open5eAbility) {
        if (open5eAbility == null || open5eAbility.isBlank()) {
            return null;
        }
        return switch (open5eAbility.trim().toLowerCase()) {
            case "strength" -> Ability.STR;
            case "dexterity" -> Ability.DEX;
            case "constitution" -> Ability.CON;
            case "intelligence" -> Ability.INT;
            case "wisdom" -> Ability.WIS;
            case "charisma" -> Ability.CHA;
            default -> null;
        };
    }

    private static DamageTypes toDamageType(String open5eType) {
        if (open5eType == null || open5eType.isBlank()) {
            return null;
        }
        try {
            return DamageTypes.valueOf(open5eType.trim().toUpperCase());
        } catch (IllegalArgumentException unknownType) {
            // Skipped rather than fatal: one unrecognised type must not
            // abort an import of 319 spells.
            return null;
        }
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}

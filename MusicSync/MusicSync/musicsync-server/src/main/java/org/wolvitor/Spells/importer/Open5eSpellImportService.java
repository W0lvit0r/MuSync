package org.wolvitor.Spells.importer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class Open5eSpellImportService {

    private final Open5eSpellClient open5eSpellClient;
    private final SpellRepository spellRepository;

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
                        // it is, and toMechanics never touches them either.
                        spellRepository.save(toMechanics(raw, existing));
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
    // so the backfill must not touch it.
    private static boolean isPristineMechanics(Spell spell) {
        return !spell.isAttackRoll() && spell.getSaveAbility() == null && spell.getDamages().isEmpty();
    }

    Spell toSpell(Open5eSpellDTO raw) {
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
        return toMechanics(raw, spell);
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

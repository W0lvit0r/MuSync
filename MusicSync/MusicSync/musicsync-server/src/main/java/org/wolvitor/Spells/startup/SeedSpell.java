package org.wolvitor.Spells.startup;

import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;

// One entry in musicsync-server/src/main/resources/seed/srd-spells.json.
// Every field org.wolvitor.Spells.entities.Spell itself carries (minus
// id/campaignId, which are DB-assigned/DM-owned, never seeded), plus two
// seed-only fields: `sourceKey` (Open5e's own `key`, e.g. "srd_acid-arrow" --
// traceability back to the snapshot; the seeder itself upserts by name, per
// the design) and `curationNote` (every v1 entry carries the same
// pre-curation note; later curation passes replace it per spell).
// `classes` (seed v3) is the spell's class list as global class source keys
// ("wizard", ...), sorted; empty when no class has the spell. The seeder
// writes it to class_spells.
public record SeedSpell(String name, int level, SpellSchool school, CastingTime castingTime, int castingTimeAmount,
                         RangeType rangeType, Integer rangeFeet, AreaOfEffectShape areaOfEffectShape,
                         Integer areaOfEffectSize, Integer areaOfEffectSize2, boolean verbalComponent,
                         boolean somaticComponent, boolean materialComponent, String materialDescription,
                         boolean concentration, boolean ritual, int duration, DurationUnit durationUnit,
                         String description, String higherLevelDescription, boolean attackRoll,
                         Ability saveAbility, Integer targetCount, List<SeedDamage> damages,
                         List<SeedUpcastRow> upcastRows, String sourceKey, List<String> classes,
                         String curationNote) {
}

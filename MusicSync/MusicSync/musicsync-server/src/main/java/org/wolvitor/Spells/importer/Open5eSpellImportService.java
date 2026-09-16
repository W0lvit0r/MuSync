package org.wolvitor.Spells.importer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class Open5eSpellImportService {

    private final Open5eSpellClient open5eSpellClient;
    private final SpellRepository spellRepository;

    public ResponseEntity<?> importSrdSpells() {
        List<Open5eSpellDTO> fetched = open5eSpellClient.fetchAllSrdSpells();

        int imported = 0;
        int skipped = 0;
        int failed = 0;
        for (Open5eSpellDTO raw : fetched) {
            // One malformed record out of ~300 must not abort the whole run:
            // the import is idempotent, so the operator can fix the outlier
            // (or ignore it) and re-run without duplicating anything.
            try {
                if (spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase(raw.getName())) {
                    skipped++;
                    continue;
                }
                spellRepository.save(toSpell(raw));
                imported++;
            } catch (Exception e) {
                failed++;
                log.warn("Failed to import spell '{}': {}", raw.getName(), e.getMessage());
            }
        }

        log.info("Open5e SRD spell import finished: {} imported, {} skipped, {} failed, {} fetched",
                imported, skipped, failed, fetched.size());
        return ResponseEntity.ok(Map.of("imported", imported, "skipped", skipped, "failed", failed,
                "total", fetched.size()));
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
        return spell;
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}

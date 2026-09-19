package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.dtos.CharacterSheet.ProficiencyLabelsDTO;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

// MUSYNC-250. Every map is derived from values() at call time rather than
// listed literally, so a constant added to any of the four enums shows up
// here without this class being touched -- ToolProficiency has already
// grown once (HERBALISM_KIT) and the importer's unmatched-token handling
// implies more will follow.
@Service
public class ProficiencyLabelService {

    public ProficiencyLabelsDTO getLabels() {
        return new ProficiencyLabelsDTO(
                labels(ArmorProficiency.values(), ArmorProficiency::getDisplayName),
                labels(WeaponProficiency.values(), WeaponProficiency::getDisplayName),
                labels(ToolProficiency.values(), ToolProficiency::getDisplayName),
                labels(Language.values(), Language::getDisplayName));
    }

    // LinkedHashMap keeps declaration order, so the serialized JSON is byte
    // -stable between calls. Callers that want a particular order (the sheet
    // sorts alphabetically by label) still sort for themselves.
    private static <E extends Enum<E>> Map<String, String> labels(E[] values, Function<E, String> displayName) {
        Map<String, String> byConstantName = new LinkedHashMap<>();
        Arrays.stream(values).forEach(value -> byConstantName.put(value.name(), displayName.apply(value)));
        return byConstantName;
    }
}

package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// Character creation B1: the picks a draft makes for one choice feature.
@Getter
@Setter
@NoArgsConstructor
public class PickDraftDTO {
    private Long featureId;
    private List<Long> optionIds = new ArrayList<>();
    private List<String> values = new ArrayList<>();
    private List<Long> skillIds = new ArrayList<>();
    // B2a P5: "STR" ...; ordered, repeats allowed. Strings so an unknown value
    // reaches the validator instead of failing JSON binding.
    private List<String> abilities = new ArrayList<>();
    // B3a: the spells picked in a spell choice, in pick order.
    private List<Long> spellIds = new ArrayList<>();
}

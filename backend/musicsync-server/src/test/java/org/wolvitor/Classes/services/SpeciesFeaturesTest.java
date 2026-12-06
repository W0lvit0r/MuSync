package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpeciesFeaturesTest {

    @Test
    void onlyGrantedFeaturesUpToTheLevelReachTheSheet() { // D13 [mutate]
        Species species = new Species(1L, 7L, null, "Goblin");
        Feature granted = new Feature(1L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        Feature choice = new Feature(2L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setKind(FeatureKind.CHOICE);
        Feature high = new Feature(3L, null, 6, "d", null, null, new ArrayList<>(), new ArrayList<>());
        species.getFeatures().addAll(List.of(granted, choice, high));

        assertThat(SpeciesFeatures.grantedFeatures(species, SpeciesFeatures.totalLevel(5)).toList())
                .containsExactly(granted);
        assertThat(SpeciesFeatures.totalLevel(0)).isEqualTo(1);
    }
}

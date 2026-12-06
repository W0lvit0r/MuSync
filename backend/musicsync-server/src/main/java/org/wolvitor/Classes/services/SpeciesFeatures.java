package org.wolvitor.Classes.services;

import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.enums.FeatureKind;

import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

// The sheet's species level gate (species D8, D13; A3), shared by the
// actions and the conditions projections.
public final class SpeciesFeatures {

    private SpeciesFeatures() {
    }

    // A character without class entries is still level 1.
    public static int totalLevel(long levelSum) {
        return (int) Math.max(1, levelSum);
    }

    // The total level behind a level-sum query, asked at most once however
    // many walks need it (the species walk; an attached feat's choice walk,
    // B2b F4) and not at all when none does.
    public static IntSupplier memoizedTotalLevel(LongSupplier levelSum) {
        int[] cached = new int[1];
        return () -> {
            if (cached[0] == 0) {
                cached[0] = totalLevel(levelSum.getAsLong());
            }
            return cached[0];
        };
    }

    // GRANTED only: CHOICE/OPTION picks belong to Character Creation.
    public static Stream<Feature> grantedFeatures(Species species, int totalLevel) {
        if (species == null || species.getFeatures() == null) {
            return Stream.empty();
        }
        return species.getFeatures().stream()
                .filter(feature -> feature.getKind() == FeatureKind.GRANTED)
                .filter(feature -> feature.getLevel() <= totalLevel);
    }
}

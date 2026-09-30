package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveFeatureResolverTest {

    private static Feature feature(String name, int level, FeatureKind kind) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(kind);
        return feature;
    }

    private static Class entry(CharacterClass linked, Subclass sub, Integer level, boolean first) {
        Class entry = new Class();
        entry.setLinkedClass(linked);
        entry.setLinkedSubclass(sub);
        entry.setLevel(level);
        entry.setFirstClass(first);
        return entry;
    }

    private static CharacterClass cleric() {
        CharacterClass cls = new CharacterClass();
        cls.setName("Cleric");
        cls.setFeatures(new ArrayList<>(List.of(
                feature("Cleric L1", 1, FeatureKind.GRANTED),
                feature("Cleric L5", 5, FeatureKind.GRANTED),
                feature("Cleric Choice", 1, FeatureKind.CHOICE))));
        return cls;
    }

    @Test
    void resolvesClassSubclassSpeciesAndFeatInOrder() {
        Subclass subclass = new Subclass();
        subclass.setFeatures(new ArrayList<>(List.of(feature("Sub L1", 1, FeatureKind.GRANTED))));
        Species species = new Species();
        species.setName("Elf");
        species.setFeatures(new ArrayList<>(List.of(
                feature("Species L1", 1, FeatureKind.GRANTED),
                feature("Species L5", 5, FeatureKind.GRANTED))));
        Feat feat = new Feat();
        feat.setName("Alert");
        feat.setFeatures(new ArrayList<>(List.of(feature("Feat part", 1, FeatureKind.GRANTED))));
        CharacterFeat row = new CharacterFeat();
        row.setFeat(feat);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(cleric(), subclass, 3, true)), species, List.of(row));

        assertEquals(List.of("Cleric L1", "Sub L1", "Species L1", "Feat part"),
                result.stream().map(a -> a.feature().getName()).toList());
        assertEquals(List.of("Cleric", "Cleric", "Elf", "Alert"),
                result.stream().map(ActiveFeature::sourceName).toList());
        assertEquals(List.of(3, 3, 3, 3), result.stream().map(ActiveFeature::levelBasis).toList());
        assertEquals(List.of(true, true, false, false), result.stream().map(ActiveFeature::fromFirstClass).toList());
    }

    @Test
    void nullLevelEntryContributesNothing() {
        assertEquals(0, ActiveFeatureResolver.grantedClassFeatures(entry(cleric(), null, null, true)).count());
    }

    @Test
    void unlinkedEntryHasNoFeaturesButItsLevelCounts() {
        Class unlinked = entry(null, null, 4, false);
        assertEquals(0, ActiveFeatureResolver.grantedClassFeatures(unlinked).count());
        assertEquals(4, ActiveFeatureResolver.totalLevel(List.of(unlinked)));
        assertTrue(ActiveFeatureResolver.resolve(List.of(unlinked), null, List.of()).isEmpty());
    }

    @Test
    void emptyEntriesAreLevelOne() {
        assertEquals(1, ActiveFeatureResolver.totalLevel(List.of()));
    }
}

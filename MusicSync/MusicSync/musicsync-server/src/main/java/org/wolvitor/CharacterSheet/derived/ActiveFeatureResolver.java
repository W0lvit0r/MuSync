package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.SpeciesFeatures;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

// Which features a character actually has -- the one gating rule shared by
// the sheet's passives (derived-sheet-values D3), the actions payload and
// the conditions projection, so the three can't drift apart.
public final class ActiveFeatureResolver {

    private ActiveFeatureResolver() {
    }

    // D17: the linked class's and subclass's GRANTED features up to the
    // entry's level. CHOICE/OPTION/SUBCLASS_SELECTION never reach the sheet.
    // A null level (the importer could not parse it) or an unlinked entry
    // yields nothing: guessing would silently grant abilities.
    public static Stream<Feature> grantedClassFeatures(Class entry) {
        if (entry.getLevel() == null || entry.getLinkedClass() == null) {
            return Stream.empty();
        }
        Stream<Feature> classFeatures = entry.getLinkedClass().getFeatures() == null
                ? Stream.empty() : entry.getLinkedClass().getFeatures().stream();
        Subclass subclass = entry.getLinkedSubclass();
        Stream<Feature> subclassFeatures = subclass == null || subclass.getFeatures() == null
                ? Stream.empty() : subclass.getFeatures().stream();
        return Stream.concat(classFeatures, subclassFeatures)
                .filter(feature -> feature.getKind() == FeatureKind.GRANTED)
                .filter(feature -> feature.getLevel() <= entry.getLevel());
    }

    public static int totalLevel(List<Class> entries) {
        return SpeciesFeatures.totalLevel(entries.stream()
                .map(Class::getLevel)
                .filter(Objects::nonNull)
                .filter(level -> level > 0)
                .mapToLong(Integer::longValue)
                .sum());
    }

    public static List<ActiveFeature> resolve(List<Class> entries, Species species, List<CharacterFeat> feats) {
        int total = totalLevel(entries);
        List<ActiveFeature> result = new ArrayList<>();
        for (Class entry : entries) {
            grantedClassFeatures(entry).forEach(feature -> result.add(new ActiveFeature(
                    feature, entry.getLinkedClass().getName(), entry.getLevel(), entry.isFirstClass())));
        }
        SpeciesFeatures.grantedFeatures(species, total)
                .forEach(feature -> result.add(new ActiveFeature(feature, species.getName(), total, false)));
        for (CharacterFeat row : feats) {
            if (row.getFeat() != null) {
                FeatFeatures.grantedFeatures(row)
                        .forEach(feature -> result.add(new ActiveFeature(feature, row.getFeat().getName(), total, false)));
            }
        }
        return result;
    }
}

package org.wolvitor.Classes.entities;

import java.util.List;

// The top of a feature tree: a class, subclass, species, feat or background. FeatureTreeOperations
// works against this, so both trees share one set of rules.
public interface FeatureRoot {
    Long getId();

    // Null for a global (seeded) root.
    Long getCampaignId();

    // Top-level features only; OPTION features hang off their CHOICE parent.
    List<Feature> getFeatures();

    // Makes this root the owner of a new top-level feature.
    void adopt(Feature feature);
}

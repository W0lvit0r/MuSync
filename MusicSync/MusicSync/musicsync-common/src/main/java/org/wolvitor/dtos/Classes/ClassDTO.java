package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.CasterProgression;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ClassDTO {
    private Long id;
    private Long campaignId;
    private String name;
    private List<FeatureDTO> features;

    // Nullable: null means the DM has never set a progression for this
    // homebrew class (CasterProgressionResolver treats that as NONE) --
    // never coerced to NONE here, so a caller can still tell "unset" from
    // "explicitly a non-caster" if it needs to.
    private CasterProgression casterProgression;

    // Hand-written rather than @AllArgsConstructor: this 4-arg shape is
    // relied on by many existing callers (ClassManagementService and its
    // tests), and widening it to 5 args would break every one of them. New
    // fields are set with setters -- same pattern as CharacterClass.java.
    public ClassDTO(Long id, Long campaignId, String name, List<FeatureDTO> features) {
        this.id = id;
        this.campaignId = campaignId;
        this.name = name;
        this.features = features;
    }
}

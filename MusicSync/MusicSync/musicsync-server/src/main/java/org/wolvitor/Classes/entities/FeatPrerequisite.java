package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.ProficiencyCategory;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

// One prerequisite of a feat (D9). Which columns are set depends on type;
// FeatService checks them.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "feat_prerequisites")
public class FeatPrerequisite implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "feat_id", nullable = false)
    private Feat feat;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FeatPrerequisiteType type;

    // MIN_LEVEL, MIN_ABILITY. Quoted: "value" is a reserved word in H2 2.x
    // (the @DataJpaTest database), same as Modification.value.
    @Column(name = "\"value\"")
    private Integer value;

    // MIN_ABILITY: at least one of these must reach value.
    @ElementCollection
    @CollectionTable(name = "feat_prerequisite_abilities", joinColumns = @JoinColumn(name = "prerequisite_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "ability", length = 16)
    @Fetch(FetchMode.SUBSELECT)
    private Set<Ability> abilities = new HashSet<>();

    // PROFICIENCY: the category and a constant name of its enum.
    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency_category", length = 16)
    private ProficiencyCategory proficiencyCategory;

    @Column(name = "proficiency_value", length = 64)
    private String proficiencyValue;

    // FEAT.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "required_feat_id")
    private Feat requiredFeat;

    // TEXT.
    @Column(length = 500)
    private String text;

    public FeatPrerequisite(Long id, Feat feat, int position, FeatPrerequisiteType type) {
        this.id = id;
        this.feat = feat;
        this.position = position;
        this.type = type;
    }
}

package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;

import java.util.ArrayList;
import java.util.List;

// Feats D10: one feat the PDF lists for a character. featName is the raw
// text; feat is the link, null when nothing matched (like
// Class.subclassName / linkedSubclass).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "character_feats")
public class CharacterFeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @Column(name = "feat_name", nullable = false, length = 120)
    private String featName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feat_id")
    private Feat feat;

    // B2b F1: the FEAT choice this feat fills; null = not attached (PDF feats).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "choice_feature_id")
    private Feature choiceFeature;

    // Order in the PDF.
    @Column(nullable = false)
    private int position;

    // D11.
    @OneToMany(mappedBy = "characterFeat", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<CharacterFeatPick> picks = new ArrayList<>();

    public CharacterFeat(Long id, Character character, String featName, Feat feat, int position) {
        this.id = id;
        this.character = character;
        this.featName = featName;
        this.feat = feat;
        this.position = position;
    }
}

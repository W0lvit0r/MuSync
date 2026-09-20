package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.CasterProgression;

import java.io.Serializable;
import java.util.List;

// Named CharacterClass, not Class, to avoid shadowing java.lang.Class in
// any file that imports both -- purely an internal naming choice, invisible
// to the wire format (ClassDTO, /classes routes) and to the FE.
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "classes")
public class CharacterClass implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    private String name;

    // Loaded with one subselect for all loaded classes (BE-4, MUSYNC-231), so
    // reading a character's feature actions doesn't query per class entry --
    // same pattern as CatalogItem.actions/passives.
    @OneToMany(mappedBy = "characterClass", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Feature> features;

    @Enumerated(EnumType.STRING)
    private CasterProgression casterProgression;
}

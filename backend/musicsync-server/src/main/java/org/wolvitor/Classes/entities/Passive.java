package org.wolvitor.Classes.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.common.entitites.CatalogItem;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "passives")
public class Passive implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "feature_id")
    private Feature feature;

    // The other possible owner (MUSYNC-220) -- same rules as Action.catalogItem.
    @ManyToOne
    @JoinColumn(name = "catalog_item_id")
    private CatalogItem catalogItem;

    // Item-owned Passives only: active only while the item is attuned.
    @Column(name = "requires_attunement")
    private boolean requiresAttunement;

    @Column(columnDefinition = "TEXT")
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Three separate lists, not one polymorphic List<Effect> -- mirrors how
    // Modification's five subtypes are each their own @OneToMany rather than
    // a unified JPA collection. "A Passive has a list of Effects" is a
    // DTO/API-layer concept, built by concatenating these three in
    // ClassManagementService.toDto, not a JPA-layer one.
    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<ModificationEffect> modificationEffects;

    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<ConditionEffect> conditionEffects;

    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<SpellEffect> spellEffects;

    // D10. Initialised here rather than widening the 7-arg constructor.
    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<ProficiencyEffect> proficiencyEffects = new ArrayList<>();

    // Hand-written instead of @AllArgsConstructor: keeps the 7-arg shape the
    // class code and its tests use. Item-owned Passives set catalogItem and
    // requiresAttunement via setters.
    public Passive(Long id, Feature feature, String name, String description,
                   List<ModificationEffect> modificationEffects, List<ConditionEffect> conditionEffects,
                   List<SpellEffect> spellEffects) {
        this.id = id;
        this.feature = feature;
        this.name = name;
        this.description = description;
        this.modificationEffects = modificationEffects;
        this.conditionEffects = conditionEffects;
        this.spellEffects = spellEffects;
    }
}

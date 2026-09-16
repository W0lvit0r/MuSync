package org.wolvitor.Classes.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "passives")
public class Passive implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "feature_id")
    private Feature feature;

    private String name;

    private String description;

    // Three separate lists, not one polymorphic List<Effect> -- mirrors how
    // Modification's five subtypes are each their own @OneToMany rather than
    // a unified JPA collection. "A Passive has a list of Effects" is a
    // DTO/API-layer concept, built by concatenating these three in
    // ClassManagementService.toDto, not a JPA-layer one.
    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ModificationEffect> modificationEffects;

    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ConditionEffect> conditionEffects;

    @OneToMany(mappedBy = "passive", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SpellEffect> spellEffects;
}

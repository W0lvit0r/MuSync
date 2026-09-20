package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A seeded PHB row: how many cantrips/spells a class knows at a given
// class level. One row per (classDefinition, classLevel) -- Task 3's
// V24__class_spell_budgets.sql enforces that pairing unique.
//
// Both count columns are nullable, and null means something different on
// each: cantripsKnown is null only for a class that has no seeded row at
// all (an "unknown" budget), never for a real zero (Paladin/Ranger get 0
// cantrips, seeded as 0). spellsKnown is null for every PREPARED caster
// (Cleric, Druid, Wizard, Paladin, Artificer) -- those classes compute
// their count from SpellBudgetCalculator instead of reading a table value.
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "class_spell_budgets",
        uniqueConstraints = @UniqueConstraint(columnNames = {"class_definition_id", "class_level"}))
public class ClassSpellBudget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "class_definition_id")
    private ClassDefinition classDefinition;

    @Column(name = "class_level")
    private int classLevel;

    @Column(name = "cantrips_known")
    private Integer cantripsKnown;

    @Column(name = "spells_known")
    private Integer spellsKnown;
}

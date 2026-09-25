package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;

// How many cantrips/spells a class knows at a given class level. One row
// per (class, classLevel) -- V28 enforces that pairing unique. Global
// classes get seeded PHB rows (ClassSpellBudgetSeeder); a homebrew class's
// rows belong to the DM (V28/D3 copied them from the global it renamed).
//
// Both count columns are nullable, and null means something different on
// each: cantripsKnown is null only for a class that has no seeded row at
// all (an "unknown" budget), never for a real zero (Paladin/Ranger get 0
// cantrips, seeded as 0). spellsKnown is null for every PREPARED caster
// (Cleric, Druid, Wizard, Paladin, Artificer) -- those classes compute
// their count from SpellBudgetCalculator instead of reading a table value.
// I6: no @UniqueConstraint element here (V32 dropped the old full
// (class_id, class_level) constraint in favor of two partial unique
// indexes -- one WHERE subclass_id IS NULL, one on (subclass_id,
// class_level) -- exactly so a class's own row and its subclasses' rows
// can share a class_level). Under ddl-auto=update, Hibernate diffs this
// annotation against the schema and would recreate the old full
// constraint if it were still declared here, blocking every subclass
// budget row this epic adds.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "class_spell_budgets")
public class ClassSpellBudget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "class_id")
    private CharacterClass characterClass;

    @Column(name = "class_level")
    private int classLevel;

    @Column(name = "cantrips_known")
    private Integer cantripsKnown;

    @Column(name = "spells_known")
    private Integer spellsKnown;

    // Seeding spec D5: EK/AT known-spell rows. Null = the class's own row.
    @ManyToOne
    @JoinColumn(name = "subclass_id")
    private Subclass subclass;

    // Hand-written instead of @AllArgsConstructor: keeps the 5-arg shape
    // existing callers (ClassManagementService.copyClass, seeders, tests)
    // use. subclass is set via its setter.
    public ClassSpellBudget(Long id, CharacterClass characterClass, int classLevel, Integer cantripsKnown, Integer spellsKnown) {
        this.id = id;
        this.characterClass = characterClass;
        this.classLevel = classLevel;
        this.cantripsKnown = cantripsKnown;
        this.spellsKnown = spellsKnown;
    }
}

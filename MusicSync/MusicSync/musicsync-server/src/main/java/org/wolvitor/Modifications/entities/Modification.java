package org.wolvitor.Modifications.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;

// Shared shape for every kind of Modification (Ability Score/AC/Initiative,
// Saving Throw, Skill, Speed, Sense). @MappedSuperclass contributes these
// columns to each concrete subclass's own table rather than creating a
// table of its own -- see CharacterValueModification, SavingThrowModification,
// SkillModification, SpeedModification, SenseModification.
//
// Deliberately not `abstract`: every concrete subclass still extends it
// normally, but keeping it instantiable lets ModificationCalculator's unit
// tests build plain `new Modification()` instances directly, with no
// JPA/Spring context needed to exercise the calculation rules.
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
public class Modification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private ModificationType type;

    @Enumerated(EnumType.STRING)
    private ModificationOrigin origin;

    // Quoted column name: "value" is a reserved keyword in H2 2.x (the
    // @DataJpaTest embedded DB), so unquoted DDL for any concrete subclass's
    // table fails with a syntax error at schema-creation time. Unaffected on
    // Postgres (production) -- an unquoted identifier there already folds to
    // this same lowercase name.
    @Column(name = "\"value\"")
    private Integer value;

    private String label;

    // Nullable: a MANUAL-origin Modification's "source" is the player
    // directly editing their sheet, not a Feature -- only a PASSIVE-origin
    // Modification points back to the Feature that granted it. Neither
    // producer exists yet this epic (Passives and manual character-sheet
    // edits are later epics); this column just needs to exist and
    // round-trip.
    @ManyToOne
    @JoinColumn(name = "source_feature_id")
    private Feature sourceFeature;
}

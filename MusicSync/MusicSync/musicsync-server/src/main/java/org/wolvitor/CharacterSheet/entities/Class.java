package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.CharacterClass;

import java.util.ArrayList;
import java.util.List;

// Named "Class" per MUSYNC-97's spec exactly (one class entry a character
// has -- multiclassing means multiple rows). Shadows java.lang.Class
// within this package; nothing here needs java.lang.Class, so that's
// safe, but never add a raw reflective `Class<?>` reference to this
// package without fully qualifying it as java.lang.Class.
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "character_classes")
public class Class {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    @ManyToOne
    @JoinColumn(name = "class_definition_id")
    private ClassDefinition classDefinition;

    // The class name exactly as parsed from the imported PDF. Kept even when
    // no ClassDefinition matched, so a homebrew class still has a name to
    // show and to resolve the campaign class by later. Matches Action.name
    // and Feature.name's length bound; the importer truncates to this same
    // 120 before it ever reaches here (ClassSpellcastingImporter), since the
    // source is an unbounded external PDF form field.
    @Column(length = 120)
    private String name;

    // The campaign's homebrew class whose Features this entry grants, or null
    // when no class of that name exists in the campaign yet. Set at import,
    // and back-filled when the DM later creates a class of that name.
    @ManyToOne
    @JoinColumn(name = "class_id")
    private CharacterClass campaignClass;

    private Integer level;

    @OneToMany(mappedBy = "characterClass", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SpellClass> spellcasting = new ArrayList<>();
}

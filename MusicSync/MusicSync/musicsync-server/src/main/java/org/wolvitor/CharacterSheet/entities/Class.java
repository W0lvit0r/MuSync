package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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

    private Integer level;

    @OneToMany(mappedBy = "characterClass", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SpellClass> spellcasting = new ArrayList<>();
}

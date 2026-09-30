package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;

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
@Table(name = "character_classes")
public class Class {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    // The class name exactly as parsed from the imported PDF (D4: kept for
    // provenance and later re-resolution). Kept even when no class matched,
    // so an unlinked entry still has a name to show and to resolve a class
    // by later. Matches Action.name
    // and Feature.name's length bound; the importer truncates to this same
    // 120 before it ever reaches here (ClassSpellcastingImporter), since the
    // source is an unbounded external PDF form field.
    @Column(length = 120)
    private String name;

    // The one class this entry uses: global or the campaign's homebrew
    // (class-model-merge D2). Null when no class matched at import; back-
    // filled when the DM later creates a class of that name.
    @ManyToOne
    @JoinColumn(name = "class_id")
    private CharacterClass linkedClass;

    // The subclass exactly as the PDF names it (D16), kept verbatim even when
    // nothing matched so the DM can see what to create or link.
    @Column(name = "subclass_name", length = 120)
    private String subclassName;

    // D12: the subclass this entry uses. Must be in the effective set of
    // linkedClass; cleared when linkedClass changes. LAZY: only the sheet
    // reads it, and its queries fetch it explicitly.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subclass_id")
    private Subclass linkedSubclass;

    private Integer level;

    // D8: the character's starting class -- saving throws and firstClassOnly
    // proficiency grants come only from it.
    @Column(name = "first_class", nullable = false)
    private boolean firstClass;

    @OneToMany(mappedBy = "characterClass", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SpellClass> spellcasting = new ArrayList<>();

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's 6-arg shape is relied on by existing callers (e.g.
    // ClassEntryAssignmentServiceTest), and widening it would break every
    // one of them. New fields (subclassName, linkedSubclass) are set with
    // setters. Same pattern as Feature.java and CharacterClass.java.
    public Class(Long id, Character character, String name, CharacterClass linkedClass, Integer level,
                 List<SpellClass> spellcasting) {
        this.id = id;
        this.character = character;
        this.name = name;
        this.linkedClass = linkedClass;
        this.level = level;
        this.spellcasting = spellcasting;
    }

    // D4: the sheet shows the linked class's name; the imported name is
    // only a fallback for an unlinked entry.
    public String displayName() {
        return linkedClass != null ? linkedClass.getName() : name;
    }
}

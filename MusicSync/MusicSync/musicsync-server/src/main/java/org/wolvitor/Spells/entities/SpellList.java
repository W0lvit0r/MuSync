package org.wolvitor.Spells.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.CharacterClass;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "spell_lists")
public class SpellList {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Never null -- a SpellList is always authored by a DM working in a
    // specific campaign, even one that only references global classes.
    // Plain Long, same convention as Spell.campaignId.
    private Long campaignId;

    private String name;

    // Global classes and this campaign's homebrew classes in one join table
    // since the class-model merge (V28, D10).
    @ManyToMany
    @JoinTable(
            name = "spell_list_classes",
            joinColumns = @JoinColumn(name = "spell_list_id"),
            inverseJoinColumns = @JoinColumn(name = "class_id")
    )
    private List<CharacterClass> classes = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "spell_list_spells",
            joinColumns = @JoinColumn(name = "spell_list_id"),
            inverseJoinColumns = @JoinColumn(name = "spell_id")
    )
    private List<Spell> spells = new ArrayList<>();
}

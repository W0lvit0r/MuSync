package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "spell_classes")
public class SpellClass {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_class_id")
    private Class characterClass;

    private String name;

    @Enumerated(EnumType.STRING)
    private Ability spellcastingAbility;

    private Integer spellSaveDC;

    private Integer spellAttackBonus;
}

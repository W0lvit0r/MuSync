package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "class_definitions")
public class ClassDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @ElementCollection
    @CollectionTable(name = "class_definition_main_abilities", joinColumns = @JoinColumn(name = "class_definition_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "ability")
    @OrderColumn(name = "ability_order")
    private List<Ability> mainAbilities = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    private Die hitDie;

    @Enumerated(EnumType.STRING)
    private CasterProgression casterProgression;
}

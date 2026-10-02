package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;

import java.util.HashSet;
import java.util.Set;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "skill_definitions")
public class SkillDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Enumerated(EnumType.STRING)
    private Ability mainAbility;

    @ElementCollection
    @CollectionTable(name = "skill_definition_views", joinColumns = @JoinColumn(name = "skill_definition_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "view")
    private Set<CharacterSheetView> views = new HashSet<>();
}

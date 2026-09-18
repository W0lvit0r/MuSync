package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

import java.io.Serializable;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "features")
public class Feature implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "class_id")
    private CharacterClass characterClass;

    private int level;

    private String description;

    // Short display label (BE-1). Distinct from description, which stays the
    // long-form text. Defaults so the hand-written constructor below can keep
    // the parameter list its ~100 existing callers use. Production writers
    // (ClassManagementService, BarbarianClassSeeder) still create Features
    // without setting this and get "Unnamed" until later tasks in this plan
    // (BE-1 Tasks 3-5) update them to set it explicitly.
    @Column(nullable = false)
    private String name = "Unnamed";

    // Nullable: a purely passive feature (e.g. Unarmored Defense) has no
    // limited-use resource at all, so both maxUses and regainAt stay null
    // together -- enforced by ClassManagementService, not the schema.
    private Integer maxUses;

    @Enumerated(EnumType.STRING)
    private RegainAt regainAt;

    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Action> actions;

    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Passive> passives;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // the ~100 existing callers use. name stays at its default.
    public Feature(Long id, CharacterClass characterClass, int level, String description,
                    Integer maxUses, RegainAt regainAt, List<Action> actions, List<Passive> passives) {
        this.id = id;
        this.characterClass = characterClass;
        this.level = level;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
        this.actions = actions;
        this.passives = passives;
    }
}

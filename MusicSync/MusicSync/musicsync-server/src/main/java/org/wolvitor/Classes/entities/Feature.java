package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

import java.io.Serializable;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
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
}

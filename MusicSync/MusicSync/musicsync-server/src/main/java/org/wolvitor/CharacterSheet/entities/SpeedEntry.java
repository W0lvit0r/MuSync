package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.enums.SpeedType;

import java.util.ArrayList;
import java.util.List;

// A sparse row: one per speed type a character actually has (most
// characters only have one or two), replacing the five always-present
// zero-defaulted columns this used to be on Character directly.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "speed_entries")
public class SpeedEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    @Enumerated(EnumType.STRING)
    private SpeedType type;

    private Integer baseValue;

    @OneToMany(mappedBy = "speedEntry", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SpeedModification> modifications = new ArrayList<>();
}

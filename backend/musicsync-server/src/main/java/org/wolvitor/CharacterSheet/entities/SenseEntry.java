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
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.enums.SenseType;

import java.util.ArrayList;
import java.util.List;

// A sparse row: one per sense type a character actually has, replacing the
// three always-present zero-defaulted columns this used to be on Character
// directly (and adding Blindsight, which those columns never covered).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sense_entries")
public class SenseEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    @Enumerated(EnumType.STRING)
    private SenseType type;

    private Integer baseValue;

    @OneToMany(mappedBy = "senseEntry", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SenseModification> modifications = new ArrayList<>();
}

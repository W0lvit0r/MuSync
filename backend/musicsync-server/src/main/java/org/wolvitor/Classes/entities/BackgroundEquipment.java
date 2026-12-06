package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.common.entitites.CatalogItem;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// One starting-equipment row of a background: one item is fixed, several are
// a choice of one. A PUT replaces the whole list, so a row's id is not stable (P5).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "background_equipment")
public class BackgroundEquipment implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "background_id", nullable = false)
    private Background background;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int quantity = 1;

    @Column(length = 255)
    private String label;

    @ManyToMany
    @JoinTable(name = "background_equipment_items",
            joinColumns = @JoinColumn(name = "equipment_id"),
            inverseJoinColumns = @JoinColumn(name = "catalog_item_id"))
    @OrderColumn(name = "position")
    @Fetch(FetchMode.SUBSELECT)
    private List<CatalogItem> items = new ArrayList<>();
}

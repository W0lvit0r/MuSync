package org.wolvitor.ConsentSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row of a single campaign's consent sheet. Unlike Topic (which is global
// and seeded once), every campaign owns its own ConsentItems and the DM can
// add, rename and delete them freely.
//
// sourceTopicId records which global Topic this item was copied from at
// provisioning time. It is null for items the DM added by hand. It exists for
// two reasons: it lets provisioning re-point old consent_selections onto the
// right new item, and it backs the unique index that makes provisioning
// race-safe.
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "consent_items")
public class ConsentItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private Integer ordering;

    @Column(name = "source_topic_id")
    private Long sourceTopicId;
}

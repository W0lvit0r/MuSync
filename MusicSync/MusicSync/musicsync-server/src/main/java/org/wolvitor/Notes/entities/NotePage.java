package org.wolvitor.Notes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.NoteVisibility;

import java.time.Instant;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "note_pages")
public class NotePage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "owner_id")
    private Long ownerId;

    private String title;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String content;

    // Self-referencing by id rather than a @ManyToOne relation - tree
    // operations (siblings, cycle checks, cascade delete) all query by this
    // plain FK instead of navigating an entity graph. Null means top-level.
    @Column(name = "parent_page_id")
    private Long parentPageId;

    // Sibling order among pages sharing the same (campaignId, ownerId,
    // parentPageId). Renumbered 0..n-1 on every create/move/delete affecting
    // that sibling list.
    private Integer position;

    @Enumerated(EnumType.STRING)
    private NoteVisibility visibility;

    private Instant updatedAt;
}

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

    // Deliberately not @Lob: on Postgres, Hibernate maps a @Lob String to a
    // JDBC CLOB, which the pgjdbc driver backs with server-side Large Objects
    // (oid + pg_largeobject) - those require an open transaction to read,
    // and blow up with "Large Objects may not be used in auto-commit mode"
    // on any plain (non-@Transactional) read. columnDefinition alone is
    // enough to get a real `text` column, bound as an ordinary string.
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

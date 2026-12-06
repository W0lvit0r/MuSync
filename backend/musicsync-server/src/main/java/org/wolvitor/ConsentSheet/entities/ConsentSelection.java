package org.wolvitor.ConsentSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConsentColor;

import java.time.Instant;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "consent_selections",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"campaign_id", "player_user_id", "topic_id"}),
                @UniqueConstraint(columnNames = {"campaign_id", "player_user_id", "consent_item_id"})
        }
)
public class ConsentSelection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "player_user_id")
    private Long playerUserId;

    // Legacy. Set only on rows written before this campaign was provisioned
    // onto ConsentItems; null on everything written since. MUSYNC-248 removes
    // it once every campaign has been provisioned.
    @ManyToOne
    @JoinColumn(name = "topic_id")
    private Topic topic;

    @ManyToOne
    @JoinColumn(name = "consent_item_id")
    private ConsentItem item;

    @Enumerated(EnumType.STRING)
    private ConsentColor color;

    private Instant updatedAt;
}

package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.Classes.entities.Feat;

import java.util.List;

public interface FeatRepository extends JpaRepository<Feat, Long> {

    List<Feat> findByCampaignIdIsNullOrderByIdAsc();

    List<Feat> findByCampaignIdOrderByIdAsc(Long campaignId);

    // D13: an exact trimmed, case-insensitive name match among the feats a
    // campaign can see, globals first. A null campaignId sees globals only.
    @Query("select f from Feat f where lower(trim(f.name)) = :normalized"
            + " and (f.campaignId is null or f.campaignId = :campaignId)"
            + " order by f.campaignId nulls first, f.id")
    List<Feat> findVisibleByNormalizedName(@Param("campaignId") Long campaignId,
                                           @Param("normalized") String normalized);
}

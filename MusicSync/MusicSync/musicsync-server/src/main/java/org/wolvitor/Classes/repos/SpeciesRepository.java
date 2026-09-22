package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.Classes.entities.Species;

import java.util.List;

public interface SpeciesRepository extends JpaRepository<Species, Long> {

    List<Species> findByCampaignIdIsNullOrderByIdAsc();

    List<Species> findByCampaignIdOrderByIdAsc(Long campaignId);

    // D14 / A8: an exact trimmed, case-insensitive name match among the
    // species a campaign can see, globals first.
    @Query("select s from Species s where lower(trim(s.name)) = :normalized"
            + " and (s.campaignId is null or s.campaignId = :campaignId)"
            + " order by s.campaignId nulls first, s.id")
    List<Species> findVisibleByNormalizedName(@Param("campaignId") Long campaignId,
                                              @Param("normalized") String normalized);
}

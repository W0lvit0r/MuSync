package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.Classes.entities.Species;

import java.util.List;
import java.util.Optional;

public interface SpeciesRepository extends JpaRepository<Species, Long> {

    List<Species> findByCampaignIdIsNullOrderByIdAsc();

    List<Species> findByCampaignIdOrderByIdAsc(Long campaignId);

    // SrdSpeciesSeedApplier: match a global by its seed key, falling back to
    // its trimmed, case-insensitive name for globals that predate the seed.
    Optional<Species> findBySourceKey(String sourceKey);

    @Query("select s from Species s where s.campaignId is null and lower(trim(s.name)) = :normalized")
    Optional<Species> findGlobalByNormalizedName(@Param("normalized") String normalized);

    // Owner ruling S5: homebrew species whose name a new global takes over.
    @Query("select s from Species s where s.campaignId is not null and lower(trim(s.name)) = :normalized")
    List<Species> findHomebrewByNormalizedName(@Param("normalized") String normalized);

    // D14 / A8: an exact trimmed, case-insensitive name match among the
    // species a campaign can see, globals first.
    @Query("select s from Species s where lower(trim(s.name)) = :normalized"
            + " and (s.campaignId is null or s.campaignId = :campaignId)"
            + " order by s.campaignId nulls first, s.id")
    List<Species> findVisibleByNormalizedName(@Param("campaignId") Long campaignId,
                                              @Param("normalized") String normalized);
}

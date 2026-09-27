package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.Classes.entities.Feat;

import java.util.List;
import java.util.Optional;

public interface FeatRepository extends JpaRepository<Feat, Long> {

    List<Feat> findByCampaignIdIsNullOrderByIdAsc();

    List<Feat> findByCampaignIdOrderByIdAsc(Long campaignId);

    // SrdFeatSeedApplier: match a global by its seed key, falling back to its
    // trimmed, case-insensitive name for globals that predate the seed.
    Optional<Feat> findBySourceKey(String sourceKey);

    @Query("select f from Feat f where f.campaignId is null and lower(trim(f.name)) = :normalized")
    Optional<Feat> findGlobalByNormalizedName(@Param("normalized") String normalized);

    // Owner ruling S5 (species), applied to feats: homebrew feats whose name
    // a new global takes over.
    @Query("select f from Feat f where f.campaignId is not null and lower(trim(f.name)) = :normalized")
    List<Feat> findHomebrewByNormalizedName(@Param("normalized") String normalized);

    // D13: an exact trimmed, case-insensitive name match among the feats a
    // campaign can see, globals first. A null campaignId sees globals only.
    @Query("select f from Feat f where lower(trim(f.name)) = :normalized"
            + " and (f.campaignId is null or f.campaignId = :campaignId)"
            + " order by f.campaignId nulls first, f.id")
    List<Feat> findVisibleByNormalizedName(@Param("campaignId") Long campaignId,
                                           @Param("normalized") String normalized);
}

package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.Classes.entities.Background;

import java.util.List;
import java.util.Optional;

public interface BackgroundRepository extends JpaRepository<Background, Long> {

    List<Background> findByCampaignIdIsNullOrderByIdAsc();

    List<Background> findByCampaignIdOrderByIdAsc(Long campaignId);

    // The seed applier: match a global by its seed key, falling back to its
    // trimmed, case-insensitive name for globals that predate the seed.
    Optional<Background> findBySourceKey(String sourceKey);

    @Query("select b from Background b where b.campaignId is null and lower(trim(b.name)) = :normalized")
    Optional<Background> findGlobalByNormalizedName(@Param("normalized") String normalized);

    // Homebrew backgrounds whose name a new global takes over.
    @Query("select b from Background b where b.campaignId is not null and lower(trim(b.name)) = :normalized")
    List<Background> findHomebrewByNormalizedName(@Param("normalized") String normalized);

    // Whether any background's equipment row offers this catalogue item.
    boolean existsByEquipment_Items_Id(Long itemId);
}

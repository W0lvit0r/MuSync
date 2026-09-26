package org.wolvitor.Spells.repos;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.Spells.entities.Spell;

import java.util.List;
import java.util.Optional;

@Repository
public interface SpellRepository extends JpaRepository<Spell, Long>, JpaSpecificationExecutor<Spell> {
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
    boolean existsByCampaignIdIsNullAndNameIgnoreCase(String name);
    Optional<Spell> findByCampaignIdIsNullAndNameIgnoreCase(String name);
    List<Spell> findByCampaignIdIsNullOrCampaignId(Long campaignId, Sort sort);

    // E0 spell-seed infra: every global spell, so SrdSpellSeedApplier can
    // warn about one the seed file no longer mentions instead of silently
    // leaving it alone with nothing said. Same precedent as
    // FeatRepository/SpeciesRepository.findByCampaignIdIsNullOrderByIdAsc.
    List<Spell> findByCampaignIdIsNull();

    // Feats D14: a trimmed, case-insensitive name match among the spells a
    // campaign can see, globals first. A null campaignId sees globals only.
    @Query("select s from Spell s where lower(trim(s.name)) = :normalized"
            + " and (s.campaignId is null or s.campaignId = :campaignId)"
            + " order by s.campaignId nulls first, s.id")
    List<Spell> findVisibleByNormalizedName(@Param("campaignId") Long campaignId,
                                            @Param("normalized") String normalized);
}

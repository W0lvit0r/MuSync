package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.CharacterClass;

import java.util.List;
import java.util.Optional;

// One repository for global (campaignId null) and homebrew classes since
// the class-model merge. Every "ByNormalizedName" query takes
// ClassNames.normalize(name) -- the same lower(trim(name)) V28's unique
// indexes use, so a lookup and the index always agree.
@Repository
public interface CharacterClassRepository extends JpaRepository<CharacterClass, Long> {
    List<CharacterClass> findByCampaignId(Long campaignId);

    // ClassManagementService's same-campaign duplicate check (409).
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);

    @Query("select c from CharacterClass c where c.campaignId is null order by c.name")
    List<CharacterClass> findGlobalClasses();

    @Query("select c from CharacterClass c where c.campaignId is null and lower(trim(c.name)) = :normalizedName")
    Optional<CharacterClass> findGlobalByNormalizedName(@Param("normalizedName") String normalizedName);

    @Query("select c from CharacterClass c where c.campaignId = :campaignId and lower(trim(c.name)) = :normalizedName")
    Optional<CharacterClass> findInCampaignByNormalizedName(@Param("campaignId") Long campaignId,
                                                            @Param("normalizedName") String normalizedName);

    @Query("select c from CharacterClass c where c.campaignId is not null and lower(trim(c.name)) = :normalizedName order by c.id")
    List<CharacterClass> findHomebrewByNormalizedName(@Param("normalizedName") String normalizedName);

    Optional<CharacterClass> findBySourceKey(String sourceKey);

    Optional<CharacterClass> findByCampaignIdAndReplacesClass_Id(Long campaignId, Long replacedClassId);
}

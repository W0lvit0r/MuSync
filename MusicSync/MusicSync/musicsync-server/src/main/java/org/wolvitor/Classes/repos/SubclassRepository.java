package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.wolvitor.Classes.entities.Subclass;

import java.util.List;
import java.util.Optional;

public interface SubclassRepository extends JpaRepository<Subclass, Long> {
    List<Subclass> findByCampaignIdIsNull();

    List<Subclass> findByCampaignId(Long campaignId);

    List<Subclass> findByParentClass_Id(Long classId);

    boolean existsByParentClass_Id(Long classId);

    // P1: subclasses.spell_list_class_id is ON DELETE RESTRICT.
    boolean existsBySpellListClass_Id(Long classId);

    // SrdSubclassSeedApplier: match a global by its seed key, falling back to
    // a global of the same parent class with the same trimmed name.
    Optional<Subclass> findBySourceKey(String sourceKey);

    @Query("select s from Subclass s where s.campaignId is null and s.parentClass.id = :classId"
            + " and lower(trim(s.name)) = :normalized")
    Optional<Subclass> findGlobalByParentAndNormalizedName(@Param("classId") Long classId,
                                                          @Param("normalized") String normalized);

    // Owner ruling F1/S5 for subclasses: homebrew subclasses attached to the
    // same global class whose name a new global subclass takes (D10).
    @Query("select s from Subclass s where s.campaignId is not null and s.parentClass.id = :classId"
            + " and lower(trim(s.name)) = :normalized")
    List<Subclass> findHomebrewByParentAndNormalizedName(@Param("classId") Long classId,
                                                        @Param("normalized") String normalized);
}

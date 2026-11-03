package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;

import java.util.List;

public interface CharacterFeatRepository extends JpaRepository<CharacterFeat, Long> {

    // D20: how many character rows link to a feat.
    long countByFeat_Id(Long featId);

    // D20: the characters that have a feat more than once.
    @Query("select cf.character.id from CharacterFeat cf where cf.feat.id = :featId"
            + " group by cf.character.id having count(cf) > 1")
    List<Long> findCharacterIdsHoldingFeatMoreThanOnce(@Param("featId") Long featId);

    // A FEAT choice is "picked" by the feat rows attached to it (B2b F1).
    boolean existsByChoiceFeature_IdIn(java.util.Collection<Long> featureIds);

    List<CharacterFeat> findByChoiceFeature_Id(Long featureId);

    // D18: the sheet's feats in one statement, feat included. The feat's
    // features, options and the rows' picks then come in one SUBSELECT per
    // level, never one query per feat (InventoryListQueryCountTest).
    @Query("select cf from CharacterFeat cf left join fetch cf.feat"
            + " where cf.character.id = :characterId order by cf.position asc, cf.id asc")
    List<CharacterFeat> findWithFeatByCharacterId(@Param("characterId") Long characterId);
}

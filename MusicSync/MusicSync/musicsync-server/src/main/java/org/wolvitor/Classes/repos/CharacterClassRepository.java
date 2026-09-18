package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.CharacterClass;

import java.util.List;

@Repository
public interface CharacterClassRepository extends JpaRepository<CharacterClass, Long> {
    List<CharacterClass> findByCampaignId(Long campaignId);
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);

    // A List, not an Optional: two campaign classes are never supposed to
    // share a name (ClassManagementService rejects that with 409 on both
    // create and rename), but this is the only way to detect a legacy or
    // hand-inserted violation instead of an Optional-returning query
    // throwing IncorrectResultSizeDataAccessException on it.
    List<CharacterClass> findByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
}

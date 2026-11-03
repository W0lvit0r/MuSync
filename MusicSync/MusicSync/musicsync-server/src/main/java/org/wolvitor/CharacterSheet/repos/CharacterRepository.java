package org.wolvitor.CharacterSheet.repos;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.CharacterSheet.entities.Character;

import java.util.List;
import java.util.Optional;

public interface CharacterRepository extends JpaRepository<Character, Long> {
    List<Character> findByCampaignIdAndOwnerId(Long campaignId, Long ownerId);
    List<Character> findByCampaignIdOrderByIdAsc(Long campaignId);
    List<Character> findByCampaignIdAndOwnerIdOrderByIdAsc(Long campaignId, Long ownerId);

    // SELECT ... FOR UPDATE: serializes attunement changes per character
    // (MUSYNC-227). Only meaningful inside a transaction.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Character c WHERE c.id = :id")
    Optional<Character> findByIdForUpdate(@Param("id") Long id);

    long countByLinkedSpecies_Id(Long speciesId);

    long countByLinkedBackground_Id(Long backgroundId);
}

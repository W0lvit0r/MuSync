package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.LocalSoundboardFile;

import java.util.List;
import java.util.Optional;

@Repository
public interface LocalSoundboardFileRepository extends JpaRepository<LocalSoundboardFile, Long> {

    @Query("""
    SELECT c FROM LocalSoundboardFile c
    WHERE c.fileName = :name
      AND c.campaign.id = :id
    """)
    Optional<LocalSoundboardFile> findByFileNameAndCampaignId(@Param("name") String name, @Param("id") long campaignId);

    @Query("""
    SELECT c FROM LocalSoundboardFile c
      WHERE c.campaign.id = :id
    """)
    Optional<List<LocalSoundboardFile>> findAllByCampaignId(@Param("id") long campaignId);

}

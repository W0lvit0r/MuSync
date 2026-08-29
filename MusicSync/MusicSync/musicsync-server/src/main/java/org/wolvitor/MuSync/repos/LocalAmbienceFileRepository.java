package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.LocalAmbienceFile;

import java.util.List;
import java.util.Optional;

@Repository
public interface LocalAmbienceFileRepository extends JpaRepository<LocalAmbienceFile, Long> {

    @Query("""
    SELECT c FROM LocalAmbienceFile c
    WHERE c.fileName = :name
      AND c.campaign.id = :id
    """)
    Optional<LocalAmbienceFile> findByFileNameAndCampaignId(@Param("name") String name, @Param("id") long campaignId);

    @Query("""
    SELECT c FROM LocalAmbienceFile c
      WHERE c.campaign.id = :id
    """)
    Optional<List<LocalAmbienceFile>> findAllByCampaignId(@Param("id") long campaignId);

}

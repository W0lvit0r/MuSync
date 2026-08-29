package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.LocalMusicFile;

import java.util.List;
import java.util.Optional;

@Repository
public interface LocalMusicFileRepository extends JpaRepository<LocalMusicFile, Long> {

    @Query("""
    SELECT c FROM LocalMusicFile c
    WHERE c.fileName = :name
      AND c.campaign.id = :id
    """)
    Optional<LocalMusicFile> findByFileNameAndCampaignId(@Param("name") String name, @Param("id") long campaignId);

    @Query("""
    SELECT c FROM LocalMusicFile c
      WHERE c.campaign.id = :id
    """)
    Optional<List<LocalMusicFile>> findAllByCampaignId(@Param("id") long campaignId);

}

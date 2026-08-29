package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.LocalAmbienceFile;
import org.wolvitor.MuSync.entities.AmbienceFile;
import org.wolvitor.MuSync.entities.AmbienceTrack;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmbienceTrackRepository extends JpaRepository<AmbienceTrack, Long> {

    @Query("""
    SELECT c FROM AmbienceTrack c
    WHERE c.fileName = :name
      AND c.campaign.id = :id
    """)
    Optional<AmbienceTrack> findByFileNameAndCampaignId(@Param("name") String name, @Param("id") long campaignId);

    @Query("""
    SELECT c FROM AmbienceTrack c
      WHERE c.campaign.id = :id
    """)
    Optional<List<AmbienceTrack>> findAllByCampaignId(@Param("id") long campaignId);

    @Query("select t from AmbienceTrack t where type(t) = AmbienceFile")
    List<AmbienceFile> findRemoteTracks();

    @Query("select t from AmbienceTrack t where type(t) = LocalAmbienceFile and t.campaign.id = :campaignId")
    List<LocalAmbienceFile> findLocalTracks(@Param("campaignId") Long campaignId);

}

package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.LocalSoundboardFile;
import org.wolvitor.MuSync.entities.SoundboardFile;
import org.wolvitor.MuSync.entities.SoundboardTrack;

import java.util.List;
import java.util.Optional;

@Repository
public interface SoundboardTrackRepository extends JpaRepository<SoundboardTrack, Long> {

    @Query("""
    SELECT c FROM SoundboardTrack c
    WHERE c.fileName = :name
      AND c.campaign.id = :id
    """)
    Optional<SoundboardTrack> findByFileNameAndCampaignId(@Param("name") String name, @Param("id") long campaignId);

    @Query("""
    SELECT c FROM SoundboardTrack c
      WHERE c.campaign.id = :id
    """)
    Optional<List<SoundboardTrack>> findAllByCampaignId(@Param("id") long campaignId);

    @Query("select t from SoundboardTrack t where type(t) = SoundboardFile")
    List<SoundboardFile> findRemoteTracks();

    @Query("select t from SoundboardTrack t where type(t) = LocalSoundboardFile and t.campaign.id = :campaignId")
    List<LocalSoundboardFile> findLocalTracks(@Param("campaignId") Long campaignId);

}

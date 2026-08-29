package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.MuSync.entities.MusicTrack;

import java.util.List;
import java.util.Optional;

@Repository
public interface MusicTrackRepository extends JpaRepository<MusicTrack, Long> {

    @Query("""
    SELECT c FROM MusicTrack c
    WHERE c.fileName = :name
      AND c.campaign.id = :id
    """)
    Optional<MusicTrack> findByFileNameAndCampaignId(@Param("name") String name, @Param("id") long campaignId);

    @Query("""
    SELECT c FROM MusicTrack c
      WHERE c.campaign.id = :id
    """)
    Optional<List<MusicTrack>> findAllByCampaignId(@Param("id") long campaignId);

    @Query("select t from MusicTrack t where type(t) = MusicFile")
    List<MusicFile> findRemoteTracks();

    @Query("select t from MusicTrack t where type(t) = LocalMusicFile and t.campaign.id = :campaignId")
    List<LocalMusicFile> findLocalTracks(@Param("campaignId") Long campaignId);

}

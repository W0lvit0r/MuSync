package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.Playlist;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlaylistRepository extends JpaRepository<Playlist, Long> {

    // 1️⃣ Find all playlists for a given campaign
    List<Playlist> findByCampaignId(Long campaignId);

    // 2️⃣ Find a playlist by its ID
    Optional<Playlist> findById(Long id);

}

package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.SoundboardGroup;

import java.util.List;
import java.util.Optional;

@Repository
public interface SoundboardGroupRepository extends JpaRepository<SoundboardGroup, Long> {

    // 1️⃣ Find all playlists for a given campaign
    List<SoundboardGroup> findByCampaignId(Long campaignId);

    // 2️⃣ Find a playlist by its ID
    Optional<SoundboardGroup> findById(Long id);

}

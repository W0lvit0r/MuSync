package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.AmbienceGroup;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmbienceGroupRepository extends JpaRepository<AmbienceGroup, Long> {

    // 1️⃣ Find all playlists for a given campaign
    List<AmbienceGroup> findByCampaignId(Long campaignId);

    // 2️⃣ Find a playlist by its ID
    Optional<AmbienceGroup> findById(Long id);

}

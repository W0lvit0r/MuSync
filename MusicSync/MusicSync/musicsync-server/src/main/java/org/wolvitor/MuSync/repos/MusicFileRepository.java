package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.MusicFile;

import java.util.Optional;

@Repository
public interface MusicFileRepository extends JpaRepository<MusicFile, Long> {

    @Query("SELECT c FROM MusicFile c " +
            "WHERE c.fileName = :name ")
    Optional<MusicFile> findByFileName(@Param("name") String name);

}

package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.SoundboardFile;

import java.util.Optional;

@Repository
public interface SoundboardFileRepository extends JpaRepository<SoundboardFile, Long> {

    @Query("SELECT c FROM SoundboardFile c " +
            "WHERE c.fileName = :name ")
    Optional<SoundboardFile> findByFileName(@Param("name") String name);

}

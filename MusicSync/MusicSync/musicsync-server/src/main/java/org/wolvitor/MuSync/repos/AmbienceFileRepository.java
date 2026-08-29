package org.wolvitor.MuSync.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.MuSync.entities.AmbienceFile;

import java.util.Optional;

@Repository
public interface AmbienceFileRepository extends JpaRepository<AmbienceFile, Long> {

    @Query("SELECT c FROM AmbienceFile c " +
            "WHERE c.fileName = :name ")
    Optional<AmbienceFile> findByFileName(@Param("name") String name);

}

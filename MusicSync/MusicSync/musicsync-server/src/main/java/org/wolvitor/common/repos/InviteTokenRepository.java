package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.common.entitites.InviteToken;

@Repository
public interface InviteTokenRepository extends JpaRepository<InviteToken, Long> {

    /**
     * Marks an unused code as used in one statement. Returns 1 if this call
     * consumed the code, 0 if it doesn't exist or was already used, so two
     * sign-ups racing for the same code can't both succeed.
     */
    @Modifying
    @Query("UPDATE InviteToken t SET t.used = true WHERE t.code = :code AND t.used = false")
    int markUsed(@Param("code") String code);
}

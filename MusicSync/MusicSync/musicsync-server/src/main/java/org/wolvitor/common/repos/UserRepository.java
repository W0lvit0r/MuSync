package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.wolvitor.common.entitites.User;

public interface UserRepository extends JpaRepository<User, Long> {
    @Query(value = "SELECT * FROM user WHERE name=?",nativeQuery = true)
    public User findByUsername(String username);

    @Query(value = "SELECT * FROM users WHERE email=?",nativeQuery = true)
    public User findByEmail(String email);
}
package com.pulsegate.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);

    @Modifying
    @Query(value = """
            INSERT INTO app_users (email, full_name, password_hash, role)
            VALUES (:email, :name, :hash, :role)
            ON CONFLICT (email) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("email") String email, @Param("name") String name,
                       @Param("hash") String hash, @Param("role") String role);
}

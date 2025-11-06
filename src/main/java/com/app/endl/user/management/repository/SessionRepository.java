package com.app.endl.user.management.repository;

import com.app.endl.user.management.model.Session;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SessionRepository extends JpaRepository<Session, Long> {

    Optional<Session> findByToken(String token);

    @Query("""
        select s
        from Session s
        where coalesce(s.lastActive, s.issuedAt) < :cutoff
        order by coalesce(s.lastActive, s.issuedAt) asc
        """)
    List<Session> findExpiredBefore(Instant cutoff, Pageable pageable);
    
    // Required for SessionService.invalidateAllForUser
    List<Session> findByUserId(Long userId);
}
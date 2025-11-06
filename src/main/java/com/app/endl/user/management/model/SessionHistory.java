package com.app.endl.user.management.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(
    name = "session_history",
    indexes = {
        @Index(name = "idx_session_history_user", columnList = "user_id"),
        @Index(name = "idx_session_history_invalidated_at", columnList = "invalidated_at")
    }
)
@Data
@NoArgsConstructor
public class SessionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 512)
    private String token;

    @Column(name = "created_at")
    private Instant createdAt;
    
    @Column(name = "issued_at")
    private Instant issuedAt; 

    @Column(name = "last_active")
    private Instant lastActive;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "invalidation_reason", length = 64)
    private String invalidationReason;

    @Column(name = "invalidated_at") 
    private Instant invalidatedAt; 
}
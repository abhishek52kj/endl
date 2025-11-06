package com.app.endl.user.management.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "user_session")
@Data
@NoArgsConstructor
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 512)
    private String token; 

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    // Required by touch/cleanup logic. Represents when the JWT was created/issued.
    @Column(name = "issued_at", nullable = false) 
    private Instant issuedAt = Instant.now(); 

    @Column(name = "last_active", nullable = false)
    private Instant lastActive = Instant.now();
    
    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;
}
package com.app.endl.user.management.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "app_user")
@Data
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username; 

    @Column(unique = true, nullable = false)
    private String email;

    // Stored HASHED using BCryptPasswordEncoder
    @Column(nullable = false)
    private String password; 

    @Column(name = "is_verified", nullable = false)
    private boolean isVerified = false;

    // Google Authenticator setup status
    @Column(name = "is_2fa_enabled", nullable = false)
    private boolean is2faEnabled = false;

    // Base32 secret key for TOTP
    @Column(name = "two_fa_secret") 
    private String twoFaSecret; 
    
    @ElementCollection(fetch = FetchType.EAGER)
    @Enumerated(EnumType.STRING)
    @CollectionTable(name = "user_role", joinColumns = @JoinColumn(name = "user_id"))
    private Set<Role> roles = new HashSet<>(Collections.singletonList(Role.USER));
}
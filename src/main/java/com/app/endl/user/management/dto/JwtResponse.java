package com.app.endl.user.management.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class JwtResponse {
    // The authentication token required for secured API calls
    private String token; 
    
    private Long id;
    private String username;
    private String email;
    
    // Optional field for front-end to confirm 2FA status, if needed
    private boolean is2faEnabled; 
}
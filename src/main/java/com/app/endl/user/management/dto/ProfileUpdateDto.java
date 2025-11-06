package com.app.endl.user.management.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateDto {
    private String email;
    private String username;

    @Size(min = 6, max = 40)
    private String newPassword;
    
    private String currentPassword;
}
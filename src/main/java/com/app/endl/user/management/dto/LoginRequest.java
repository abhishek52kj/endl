package com.app.endl.user.management.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Login payload for username/password and optional TOTP code.
 * Field names must match JSON body keys.
 */
public class LoginRequest {

    @NotBlank
    private String username;

    @NotBlank
    private String password;

    // Optional: present only when 2FA is enabled for the user
    private String otpCode;

    public LoginRequest() {}

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getOtpCode() { return otpCode; }
    public void setOtpCode(String otpCode) { this.otpCode = otpCode; }
}

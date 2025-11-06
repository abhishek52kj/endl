package com.app.endl.user.management.service;

import com.app.endl.user.management.dto.MessageResponse;
import com.app.endl.user.management.dto.ProfileUpdateDto;
import com.app.endl.user.management.model.User;
import com.app.endl.user.management.repository.UserRepository;
import com.app.endl.user.management.util.TotpManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpManager totpManager;

    @Value("${app.2fa.issuer:ENdL_App}")
    private String appIssuer;

    @Transactional
    public void updateProfile(User user, ProfileUpdateDto dto) {
        if (dto.getNewPassword() != null && dto.getCurrentPassword() != null) {
            if (!passwordEncoder.matches(dto.getCurrentPassword(), user.getPassword())) {
                throw new SecurityException("Current password mismatch.");
            }
            user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        }
        
        if (dto.getUsername() != null && !dto.getUsername().equals(user.getUsername())) {
             user.setUsername(dto.getUsername());
        }
        if (dto.getEmail() != null && !dto.getEmail().equals(user.getEmail())) {
             user.setEmail(dto.getEmail());
        }
        
        userRepository.save(user);
    }

    @Transactional
    public Map<String, String> initiate2faSetup(User user) {
        String secret = totpManager.generateNewSecret();
        
        user.setTwoFaSecret(secret); 
        userRepository.save(user);
        
        String otpAuthUri = totpManager.getOtpAuthUrl(secret, appIssuer, user.getEmail());
        
        String qrCodeImage = totpManager.getQrCodeAsBase64Image(secret, appIssuer, user.getEmail());

        Map<String, String> response = new HashMap<>();
        response.put("secret", secret);
        response.put("qrCodeImage", qrCodeImage); 
        response.put("otpAuthUri", otpAuthUri);
        return response;
    }

    public byte[] getQrCodeImage(User user) {
        if (user.getTwoFaSecret() == null) {
            throw new IllegalStateException("2FA setup not initiated.");
        }
        String secret = user.getTwoFaSecret();
        
        return totpManager.generateQrCodeImageBytes(secret, appIssuer, user.getEmail());
    }

    @Transactional
    public void finalize2faSetup(User user, String code) {
        String secret = user.getTwoFaSecret();
        if (secret == null) {
            throw new IllegalStateException("2FA setup not initiated for this user.");
        }

        if (!totpManager.verifyCode(secret, code)) {
            throw new SecurityException("Invalid 2FA verification code.");
        }

        user.set2faEnabled(true);
        userRepository.save(user);
    }
}
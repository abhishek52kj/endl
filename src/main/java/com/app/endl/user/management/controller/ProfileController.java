package com.app.endl.user.management.controller;

import com.app.endl.user.management.dto.MessageResponse;
import com.app.endl.user.management.dto.ProfileUpdateDto;
import com.app.endl.user.management.model.User;
import com.app.endl.user.management.repository.UserRepository;
import com.app.endl.user.management.service.ProfileService;
import com.app.endl.user.management.util.TotpManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    @Autowired private ProfileService profileService;
    @Autowired private UserRepository userRepository;
    @Autowired private TotpManager totpManager;

    private User getCurrentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found!"));
    }

    @GetMapping
    public ResponseEntity<User> getProfile(@AuthenticationPrincipal UserDetails userDetails) {
        User user = getCurrentUser(userDetails.getUsername());
        user.setPassword(null); 
        user.setTwoFaSecret(null);
        return ResponseEntity.ok(user);
    }

    @PutMapping
    public ResponseEntity<MessageResponse> updateProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody ProfileUpdateDto profileUpdateDto) {
        
        User user = getCurrentUser(userDetails.getUsername());
        profileService.updateProfile(user, profileUpdateDto);
        return ResponseEntity.ok(new MessageResponse("Profile updated successfully."));
    }

    @PostMapping("/2fa/setup")
    public ResponseEntity<?> initiate2faSetup(@AuthenticationPrincipal UserDetails userDetails) {
        User user = getCurrentUser(userDetails.getUsername());
        Map<String, String> response = profileService.initiate2faSetup(user);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/2fa/verify")
    public ResponseEntity<MessageResponse> verify2faSetup(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, String> request) {
        
        String code = request.get("code");
        if (code == null) {
            return ResponseEntity.badRequest().body(new MessageResponse("OTP code is required."));
        }

        User user = getCurrentUser(userDetails.getUsername());
        profileService.finalize2faSetup(user, code);
        return ResponseEntity.ok(new MessageResponse("2FA setup finalized and enabled successfully."));
    }

    @GetMapping(value = "/2fa/qr-code", produces = "image/png")
    public ResponseEntity<byte[]> getQrCodeImage(@AuthenticationPrincipal UserDetails userDetails) {
        User user = getCurrentUser(userDetails.getUsername());
        try {
            byte[] imageBytes = profileService.getQrCodeImage(user);
            return ResponseEntity.ok(imageBytes);
        } catch (IllegalStateException e) {
            return ResponseEntity.notFound().build(); 
        }
    }
}
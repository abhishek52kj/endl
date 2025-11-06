package com.app.endl.user.management.controller;

import com.app.endl.user.management.dto.LoginRequest;
import com.app.endl.user.management.dto.MessageResponse;
import com.app.endl.user.management.dto.SignupRequest;
import com.app.endl.user.management.model.User;
import com.app.endl.user.management.repository.UserRepository;
import com.app.endl.user.management.service.AuthService;
import com.app.endl.user.management.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SessionService sessionService;
    private final UserRepository userRepository;

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            Object response = authService.login(request);

            if (response instanceof MessageResponse messageResponse) {
                return ResponseEntity.status(messageResponse.getStatus()).body(messageResponse);
            }
            return ResponseEntity.ok(response);
            
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new MessageResponse("Invalid Credentials.", HttpStatus.UNAUTHORIZED.value()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new MessageResponse(e.getMessage(), HttpStatus.FORBIDDEN.value()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new MessageResponse("An internal error occurred: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR.value()));
        }
    }

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request) {
        MessageResponse response = authService.signup(request);
        return ResponseEntity.status(response.getStatus()).body(response);
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<MessageResponse> resendOtp(@RequestParam String email) {
        try {
            User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found for resend request."));
            
            if (user.isVerified()) {
                return ResponseEntity.badRequest().body(new MessageResponse("User email is already verified."));
            }
            
            authService.resendVerificationEmail(user); 
            
            return ResponseEntity.ok(new MessageResponse("New OTP sent successfully."));
        } catch (SecurityException e) {
            // Handles throttling error from OtpService/AuthService
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new MessageResponse(e.getMessage(), HttpStatus.TOO_MANY_REQUESTS.value()));
        }
    }
    
    @PostMapping("/verify-email")
    public ResponseEntity<MessageResponse> verifyEmail(@RequestParam String email, @RequestParam String otp) {
        try {
            return ResponseEntity.ok(authService.verifyEmail(email, otp));
        } catch (SecurityException e) {
            return ResponseEntity.badRequest().body(new MessageResponse(e.getMessage(), HttpStatus.BAD_REQUEST.value()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(@RequestHeader(name = "Authorization", required = false) String authz) {
        String token = extractBearer(authz);
        if (!StringUtils.hasText(token)) {
            return ResponseEntity.badRequest().body(new MessageResponse("Missing Bearer token", HttpStatus.BAD_REQUEST.value()));
        }
        sessionService.invalidate(token, "MANUAL_LOGOUT");
        return ResponseEntity.ok(new MessageResponse("Successfully logged out."));
    }

    @PostMapping("/logout/all")
    public ResponseEntity<MessageResponse> logoutAll() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        
        if (auth == null || !auth.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new MessageResponse("Unauthorized", HttpStatus.UNAUTHORIZED.value()));
        }
        
        String username = auth.getName();
        User u = userRepository.findByUsername(username)
            .orElseThrow(() -> new RuntimeException("Authenticated user not found in DB."));

        int n = sessionService.invalidateAllForUser(u.getId(), "LOGOUT_ALL_DEVICES");
        return ResponseEntity.ok(new MessageResponse("Revoked " + n + " session(s)"));
    }

    private static String extractBearer(String header) {
        if (header == null) return null;
        if (!header.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        String v = header.substring(7).trim();
        return v.isEmpty() ? null : v;
    }
}
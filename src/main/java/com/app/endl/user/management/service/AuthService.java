package com.app.endl.user.management.service;

import com.app.endl.user.management.dto.JwtResponse;
import com.app.endl.user.management.dto.LoginRequest;
import com.app.endl.user.management.dto.MessageResponse;
import com.app.endl.user.management.dto.SignupRequest;
import com.app.endl.user.management.model.Session;
import com.app.endl.user.management.model.User;
import com.app.endl.user.management.repository.SessionRepository;
import com.app.endl.user.management.repository.UserRepository;
import com.app.endl.user.management.util.JwtTokenProvider;
import com.app.endl.user.management.util.TotpManager;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final OtpService otpService;
    private final TotpManager totpManager;

    private static final String PURPOSE_VERIFY_EMAIL = "VERIFY_EMAIL";

    @Transactional
    public MessageResponse signup(SignupRequest request) {
        if (userRepository.findByUsername(request.getUsername()).isPresent()) {
            return new MessageResponse("Username already taken.", HttpStatus.BAD_REQUEST.value());
        }
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            return new MessageResponse("Email already registered.", HttpStatus.BAD_REQUEST.value());
        }

        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setEmail(request.getEmail().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setVerified(false);
        userRepository.save(user);

        otpService.generateAndSendEmailOtp(user, PURPOSE_VERIFY_EMAIL);
        return new MessageResponse("User registered successfully. Email verification required.", HttpStatus.CREATED.value());
    }

    @Transactional
    public Object login(LoginRequest request) {
        Optional<User> optUser = userRepository.findByUsername(request.getUsername());
        if (optUser.isEmpty()) {
            throw new BadCredentialsException("Invalid credentials.");
        }
        User user = optUser.get();

        if (!user.isVerified()) {
            otpService.generateAndSendEmailOtp(user, PURPOSE_VERIFY_EMAIL);
            throw new SecurityException("Email verification required. A new OTP has been sent.");
        }

        if (user.is2faEnabled()) {
            String otp = request.getOtpCode();
            if (otp == null || otp.isBlank()) {
                return new MessageResponse("2FA enabled. Provide otpCode.", HttpStatus.ACCEPTED.value());
            }
            
            boolean ok = totpManager.verifyCode(user.getTwoFaSecret(), otp); 
            if (!ok) {
                throw new BadCredentialsException("Invalid 2FA code.");
            }
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(), request.getPassword()
                )
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        Session session = new Session();
        session.setUser(user);
        session.setToken(jwt);
        session.setCreatedAt(Instant.now());
        session.setLastActive(Instant.now());
        sessionRepository.save(session);

        return new JwtResponse(jwt, user.getId(), user.getUsername(), user.getEmail(), user.is2faEnabled());
    }

    @Transactional
    public MessageResponse verifyEmail(String email, String otpCode) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new BadCredentialsException("User not found."));
        
        if (user.isVerified()) {
            return new MessageResponse("Email is already verified.");
        }

        if (otpService.verifyEmailOtp(user, otpCode, PURPOSE_VERIFY_EMAIL)) {
            user.setVerified(true);
            userRepository.save(user);
            return new MessageResponse("Email verified successfully.");
        } else {
            throw new SecurityException("Invalid or expired OTP.");
        }
    }

    @Transactional
    public void resendVerificationEmail(User user) {
        otpService.generateAndSendEmailOtp(user, PURPOSE_VERIFY_EMAIL);
    }

}
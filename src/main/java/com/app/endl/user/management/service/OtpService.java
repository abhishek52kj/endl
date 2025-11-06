package com.app.endl.user.management.service;

import com.app.endl.user.management.model.Otp;
import com.app.endl.user.management.model.User;
import com.app.endl.user.management.repository.OtpRepository;
import com.app.endl.user.management.util.TotpManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Random;

@Service
@Slf4j
@RequiredArgsConstructor
public class OtpService {

    private final OtpRepository otpRepository;
    private final MailService mailService;
    private final TotpManager totpManager;

    @Value("${app.otp.resend-throttle-seconds:60}")
    private long resendThrottleSeconds;
    
    private static final long OTP_VALIDITY_MINUTES = 5;

    @Transactional
    public void generateAndSendEmailOtp(User user, String purpose) {
        otpRepository.findTopByUserAndPurposeOrderByExpiryTimeDesc(user, purpose)
            .ifPresent(latestOtp -> {
                Instant canResendAfter = latestOtp.getExpiryTime().minus(OTP_VALIDITY_MINUTES, ChronoUnit.MINUTES).plusSeconds(resendThrottleSeconds);
                if (Instant.now().isBefore(canResendAfter)) {
                    long remaining = ChronoUnit.SECONDS.between(Instant.now(), canResendAfter);
                    throw new SecurityException("OTP already sent. Please wait " + remaining + " seconds before requesting a new code.");
                }
            });

        otpRepository.deleteByUserAndPurpose(user, purpose); 

        String otpCode = generateNumericOtp(6);
        Instant expiryTime = Instant.now().plus(OTP_VALIDITY_MINUTES, ChronoUnit.MINUTES);

        Otp otp = new Otp();
        otp.setUser(user);
        otp.setOtpCode(otpCode);
        otp.setExpiryTime(expiryTime);
        otp.setPurpose(purpose);
        
        otpRepository.save(otp);

        try {
            mailService.sendOtpEmail(user.getEmail(), otpCode);
        } catch (Exception ex) {
            log.warn("Non-fatal: Failed to send OTP email to {}. OTP is saved in DB.", user.getEmail());
        }
    }

    @Transactional
    public boolean verifyEmailOtp(User user, String otpCode, String purpose) {
        Otp otp = otpRepository.findByUserAndOtpCodeAndPurpose(user, otpCode, purpose).orElse(null);

        if (otp == null) return false;
        
        if (otp.getExpiryTime().isBefore(Instant.now())) {
            otpRepository.delete(otp);
            return false;
        }

        otpRepository.delete(otp);
        return true;
    }

    public boolean verifyTotp(String secret, String code) {
        return totpManager.verifyCode(secret, code);
    }
    
    @Transactional
    public void verify(User user, String purpose, String code) {
        boolean ok = verifyEmailOtp(user, code, purpose);
        if (!ok) {
            throw new BadCredentialsException("Invalid or expired OTP.");
        }
    }

    private String generateNumericOtp(int length) {
        Random random = new Random();
        StringBuilder otp = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            otp.append(random.nextInt(10));
        }
        return otp.toString();
    }
}
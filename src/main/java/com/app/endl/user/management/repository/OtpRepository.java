package com.app.endl.user.management.repository;

import com.app.endl.user.management.model.Otp;
import com.app.endl.user.management.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OtpRepository extends JpaRepository<Otp, Long> {
    void deleteByUserAndPurpose(User user, String purpose);
    
    Optional<Otp> findByUserAndOtpCodeAndPurpose(User user, String otpCode, String purpose);
    Optional<Otp> findTopByUserAndPurposeOrderByExpiryTimeDesc(User user, String purpose); 
}
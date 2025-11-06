package com.app.endl.user.management.util;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.QrGenerator;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.time.TimeProvider;
import dev.samstevens.totp.util.Utils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TotpManager {

    private final SecretGenerator secretGenerator = new DefaultSecretGenerator();
    private final CodeGenerator codeGenerator = new DefaultCodeGenerator();
    private final TimeProvider timeProvider = new SystemTimeProvider();
    private final CodeVerifier codeVerifier = new DefaultCodeVerifier(codeGenerator, timeProvider);

    @Value("${app.2fa.issuer:ENdL_App}")
    private String defaultIssuer;

    public String generateNewSecret() {
        return secretGenerator.generate();
    }

    /**
     * Verify a TOTP code for the given secret.
     *
     * @param secret base32 secret
     * @param code   6-digit code from authenticator
     * @return true if valid for the current time window
     */
    public boolean verifyCode(String secret, String code) {
        return codeVerifier.isValidCode(secret, code);
    }

    private QrData buildQrData(String secret, String issuer, String accountName) {
        return new QrData.Builder()
                .label(accountName)
                .secret(secret)
                .issuer(issuer)
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();
    }

    public String getOtpAuthUrl(String secret, String issuer, String accountName) {
        return buildQrData(secret, issuer, accountName).getUri();
    }

    public String getQrCodeAsBase64Image(String secret, String issuer, String accountName) {
        try {
            QrData qrData = buildQrData(secret, issuer, accountName);
            QrGenerator generator = new ZxingPngQrGenerator();
            byte[] imageData = generator.generate(qrData);
            return Utils.getDataUriForImage(imageData, generator.getImageMimeType());
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate QR code image", e);
        }
    }

    public String generateSecret() {
        return generateNewSecret();
    }

    public boolean verify(String code, String secret) {
        return verifyCode(secret, code);
    }

    public String getOtpAuthUrl(String secret, String accountName) {
        return getOtpAuthUrl(secret, defaultIssuer, accountName);
    }

    public String getQrCodeAsBase64Image(String secret, String accountName) {
        return getQrCodeAsBase64Image(secret, defaultIssuer, accountName);
    }

    public byte[] generateQrCodeImageBytes(String secret, String issuer, String accountName) {
        try {
            QrData qrData = buildQrData(secret, issuer, accountName);
            QrGenerator generator = new ZxingPngQrGenerator();
            return generator.generate(qrData); // Returns raw PNG byte array
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate QR code image bytes", e);
        }
    }
}

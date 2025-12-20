// File: BankApplication/src/main/java/com/BankApplication/BankApplication/BankServiceimpl/OtpServiceImpl.java
package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.BankService.EmailService;
import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.Entity.Otp;
import com.BankApplication.BankApplication.dto.EmailDetails; // Import added
import com.BankApplication.BankApplication.repository.OptRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Random;

@Service
public class OtpServiceImpl implements OtpService {

    @Autowired
    private OptRepository otpRepository;

    @Autowired
    private EmailService emailService;

    // CHANGED: Long userId -> String identifier
    @Override
    public void sendOtp(String identifier, String purpose, String channel) {

        String otp = String.format("%06d", new Random().nextInt(999999));
        String hash = sha256(otp);

        Otp otpEntity = new Otp();
        otpEntity.setIdentifier(identifier); // Set email/accountNo
        otpEntity.setOtpHash(hash);
        otpEntity.setPurpose(purpose);
        otpEntity.setExpiry(LocalDateTime.now().plusMinutes(5));
        otpEntity.setAttempts(0);
        otpEntity.setVerified(false);

        otpRepository.save(otpEntity);

        if (channel.equalsIgnoreCase("EMAIL")) {
            // We construct the email manually here to avoid looking up User in DB
            EmailDetails emailDetails = EmailDetails.builder()
                    .recipient(identifier) // Send directly to the email string
                    .Subject("Your OTP Code")
                    .messageBody("Your OTP for " + purpose + " is: " + otp + "\nValid for 5 minutes.")
                    .build();

            emailService.sendEmailAlert(emailDetails);
        }
    }

    // CHANGED: Long userId -> String identifier
    @Override
    public boolean verifyOtp(String identifier, String otp, String purpose) {

        Otp otpEntity = otpRepository
                // Use the new repository method
                .findTopByIdentifierAndPurposeAndVerifiedFalseOrderByExpiryDesc(identifier, purpose)
                .orElseThrow(() -> new RuntimeException("OTP not found or expired"));

        // OTP expiry check
        if (otpEntity.getExpiry().isBefore(LocalDateTime.now())) {
            return false;
        }

        // Too many attempts check
        if (otpEntity.getAttempts() >= 3) {
            return false;
        }

        // Hash check
        String providedHash = sha256(otp);

        if (!otpEntity.getOtpHash().equals(providedHash)) {
            otpEntity.setAttempts(otpEntity.getAttempts() + 1);
            otpRepository.save(otpEntity);
            return false;
        }

        otpEntity.setVerified(true);
        otpRepository.save(otpEntity);
        return true;
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes());
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
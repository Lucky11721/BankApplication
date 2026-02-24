package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.BankService.EmailService;
import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.BankService.SmsService;
import com.BankApplication.BankApplication.Entity.Otp;
import com.BankApplication.BankApplication.dto.EmailDetails;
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

    @Autowired
    private SmsService smsService;

    @Override
    public void sendOtp(String identifier, String purpose, String channel) {
        // 1. Generate OTP
        String otp = String.format("%06d", new Random().nextInt(999999));

        // Print the OTP to the console so you can easily copy it during testing
        System.out.println("====== NEW OTP GENERATED ======");
        System.out.println("Identifier: " + identifier);
        System.out.println("Purpose: " + purpose);
        System.out.println("OTP: " + otp);
        System.out.println("===============================");

        String dbIdentifier = identifier;
        if ("SMS".equalsIgnoreCase(channel)) {
            dbIdentifier = sanitizePhoneNumber(identifier);
        }

        // 3. Hash OTP & Save to DB
        String hash = sha256(otp);

        Otp otpEntity = new Otp();
        otpEntity.setIdentifier(dbIdentifier);
        otpEntity.setOtpHash(hash);
        otpEntity.setPurpose(purpose);
        otpEntity.setExpiry(LocalDateTime.now().plusMinutes(5));
        otpEntity.setAttempts(0);
        otpEntity.setVerified(false);

        otpRepository.save(otpEntity);

        if ("EMAIL".equalsIgnoreCase(channel)) {
            EmailDetails emailDetails = EmailDetails.builder()
                    .recipient(dbIdentifier)
                    .subject("Bank Action Required: " + purpose)
                    .messageBody("Your OTP for " + purpose + " is: " + otp + "\nValid for 5 minutes.")
                    .build();
            emailService.sendEmailAlert(emailDetails);

        } else if ("SMS".equalsIgnoreCase(channel)) {
            String sendToNumber = "+91" + dbIdentifier;
            System.out.println("Sending Twilio SMS to: " + sendToNumber);
            smsService.sendOtp(sendToNumber, otp);
        }
    }

    @Override
    public boolean verifyOtp(String identifier, String otp, String purpose) {
        System.out.println("\n--- STARTING OTP VERIFICATION ---");

        // Safety check for missing data
        if (otp == null || otp.trim().isEmpty() || identifier == null || identifier.trim().isEmpty()) {
            System.out.println("❌ FAIL: The OTP or Identifier provided by the controller is null or empty!");
            return false;
        }

        // Clean up accidental spaces from Postman copying (CRITICAL FIX)
        otp = otp.trim();
        identifier = identifier.trim();

        System.out.println("1. Identifier Received: '" + identifier + "'");
        System.out.println("2. OTP Received: '" + otp + "'");
        System.out.println("3. Purpose: '" + purpose + "'");

        // Sanitize input to match what is in the DB
        if (identifier.matches(".*\\d+.*") && !identifier.contains("@")) {
            identifier = sanitizePhoneNumber(identifier);
            System.out.println("4. Sanitized Phone Number: '" + identifier + "'");
        }

        Otp otpEntity = otpRepository
                .findTopByIdentifierAndPurposeAndVerifiedFalseOrderByExpiryDesc(identifier, purpose)
                .orElse(null);

        if (otpEntity == null) {
            System.out.println("FAIL: Could not find an active OTP in the database for this identifier and purpose.");
            return false;
        }

        if (otpEntity.getExpiry().isBefore(LocalDateTime.now())) {
            System.out.println("❌ FAIL: OTP has expired.");
            return false;
        }

        if (otpEntity.getAttempts() >= 3) {
            System.out.println("❌ FAIL: Maximum attempts reached (Account locked for this OTP).");
            return false;
        }

        String providedHash = sha256(otp);
        System.out.println("5. Hash Generated from User Input: " + providedHash);
        System.out.println("6. Hash Stored in Database:        " + otpEntity.getOtpHash());

        if (!otpEntity.getOtpHash().equals(providedHash)) {
            System.out.println("❌ FAIL: The hashes do not match! The OTP is incorrect.");
            otpEntity.setAttempts(otpEntity.getAttempts() + 1);
            otpRepository.save(otpEntity);
            return false;
        }

        System.out.println("✅ SUCCESS: OTP Verified Perfectly!");
        otpEntity.setVerified(true);
        otpRepository.save(otpEntity);
        return true;
    }

    private String sanitizePhoneNumber(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("[^0-9]", "");
        // Extract last 10 digits
        if (digits.length() > 10) {
            return digits.substring(digits.length() - 10);
        }
        return digits;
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
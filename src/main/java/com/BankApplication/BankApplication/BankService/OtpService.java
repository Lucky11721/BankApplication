package com.BankApplication.BankApplication.BankService;

public interface OtpService {
    void sendOtp(String email, String purpose, String identifier);
    boolean verifyOtp(String identifier, String otp, String purpose);
}

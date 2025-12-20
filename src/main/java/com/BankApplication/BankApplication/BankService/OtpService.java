package com.BankApplication.BankApplication.BankService;

public interface OtpService {
    void sendOtp(String identifier, String purpose, String email);
    boolean verifyOtp(String identifier, String otp, String purpose);
}

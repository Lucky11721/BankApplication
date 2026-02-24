package com.BankApplication.BankApplication.controller;

import com.BankApplication.BankApplication.BankService.EmailService;
import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.BankService.UserService;
import com.BankApplication.BankApplication.dto.BankResponse;
import com.BankApplication.BankApplication.dto.CreditDebitRequest;
import com.BankApplication.BankApplication.dto.EmailDetails;
import com.BankApplication.BankApplication.dto.TransferRequest;
import com.BankApplication.BankApplication.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transaction")
@CrossOrigin(origins = "*")
public class TransactionController {

    @Autowired
    OtpService otpService;

    @Autowired
    UserService userService;

    @Autowired
    EmailService emailService; // For Alerts Only

    @Autowired
    UserRepository userRepository;


    @Operation(summary = "Send OTP for Debit/Transfer", description = "Sends SMS OTP to registered phone number")
    @PostMapping("/send-otp")
    public ResponseEntity<?> sendTransactionOtp(@RequestBody CreditDebitRequest request) {

        // 1. Validate Input
        if (request.getAccountNumber() == null || request.getAccountNumber().isEmpty()) {
            return ResponseEntity.badRequest().body("Account Number is required to fetch phone number.");
        }

        // 2. Fetch Phone Number
        String phoneNumber = userRepository.getPhoneNumberByAccountNumber(request.getAccountNumber());

        if (phoneNumber == null) {
            return ResponseEntity.badRequest().body("Account not found or no phone number linked.");
        }

        // 3. Send OTP to Phone Only
        otpService.sendOtp(phoneNumber, "TRANSACTION", "SMS");

        return ResponseEntity.ok("OTP sent to mobile number ending in " + phoneNumber.substring(Math.max(0, phoneNumber.length() - 4)));
    }

    // --------------------------------------------------------------------------------
    // 2. DEBIT (Verify Phone OTP -> Debit -> Email Alert)
    // --------------------------------------------------------------------------------
    @Operation(summary = "Debit Money", description = "Requires OTP in header 'X-OTP'")
    @PostMapping("/debit")
    public BankResponse debit(@RequestBody CreditDebitRequest request,
                              @RequestHeader(value = "X-OTP", required = false) String otp) {

        // 1. Security Check
        if (otp == null || otp.isEmpty()) {
            return new BankResponse("401", "Missing OTP. Please request OTP first.", null);
        }

        String phoneNumber = userRepository.getPhoneNumberByAccountNumber(request.getAccountNumber());
        String email = userRepository.getEmailByAccountNumber(request.getAccountNumber());

        if (phoneNumber == null) {
            return new BankResponse("404", "Account not found.", null);
        }

        // A. Verify Phone OTP
        boolean isVerified = otpService.verifyOtp(phoneNumber, otp, "TRANSACTION");
        if (!isVerified) {
            return new BankResponse("403", "Invalid or Expired Mobile OTP", null);
        }

        // B. Perform Debit
        BankResponse response = userService.DebitAmount(request);

        // C. Send Email Alert (If success)
        if (response.getResponseCode() != null &&
                (response.getResponseCode().equals("002") || response.getResponseCode().equals("200"))) {

            if (email != null) {
                EmailDetails alert = EmailDetails.builder()
                        .recipient(email)
                        .subject("Transaction Alert: Debit")
                        .messageBody("Your account was debited by $" + request.getAmount() + ". Current Balance: Check App.")
                        .build();
                emailService.sendEmailAlert(alert);
            }
        }

        return response;
    }

    // --------------------------------------------------------------------------------
    // 3. TRANSFER (Verify Phone OTP -> Transfer -> Email Alert)
    // --------------------------------------------------------------------------------
    @Operation(summary = "Transfer Money", description = "Requires OTP in header 'X-OTP'")
    @PostMapping("/transfer")
    public BankResponse transfer(@RequestBody TransferRequest request,
                                 @RequestHeader(value = "X-OTP", required = false) String otp) {

        // 1. Security Check
        if (otp == null || otp.isEmpty()) {
            return new BankResponse("401", "Missing OTP.", null);
        }

        String senderAccount = request.getSenderAccountNumber();

        String senderPhone = userRepository.getPhoneNumberByAccountNumber(senderAccount);
        String senderEmail = userRepository.getEmailByAccountNumber(senderAccount);

        if (senderPhone == null) {
            return new BankResponse("404", "Sender account not found.", null);
        }
        boolean isVerified = otpService.verifyOtp(senderPhone, otp, "TRANSACTION");
        if (!isVerified) {
            return new BankResponse("403", "Invalid Mobile OTP", null);
        }

        // B. Perform Transfer
        BankResponse response = userService.transferAmount(request);

        // C. Send Email Alert
        if (response.getResponseCode() != null && response.getResponseCode().equals("200")) {
            if (senderEmail != null) {
                EmailDetails alert = EmailDetails.builder()
                        .recipient(senderEmail)
                        .subject("Transaction Alert: Transfer")
                        .messageBody("You transferred $" + request.getAmount() + " to " + request.getReceiverAccountNumber())
                        .build();
                emailService.sendEmailAlert(alert);
            }
        }

        return response;
    }
}
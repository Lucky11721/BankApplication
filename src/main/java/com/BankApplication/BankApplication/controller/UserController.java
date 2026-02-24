package com.BankApplication.BankApplication.controller;

import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.BankService.SmsService;
import com.BankApplication.BankApplication.BankService.UserService;
import com.BankApplication.BankApplication.Entity.User;
import com.BankApplication.BankApplication.dto.*;
import com.BankApplication.BankApplication.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/user")
@CrossOrigin(origins = "*")
@Tag(name = "User Account Management", description = "Registration, Enquiries, and Secure Transactions")
@FieldDefaults(makeFinal = true ,  level = AccessLevel.PRIVATE)
public class UserController {


    UserService userService;


    OtpService otpService;


    UserRepository userRepository;


    SmsService smsService;

    public UserController(UserService userService, OtpService otpService, UserRepository userRepository, SmsService smsService) {
        this.userService = userService;
        this.otpService = otpService;
        this.userRepository = userRepository;
        this.smsService = smsService;
    }

    // =================================================================================
    // SECTION 1: SECURE REGISTRATION (Verify First -> Create Later)
    // =================================================================================

    // STEP 1: Check Duplicates & Send OTP
    @Operation(summary = "Registration Step 1: Check Availability & Send OTPs")
    @PostMapping("/register/send-otp")
    public ResponseEntity<?> sendRegisterOtp(@RequestBody UserRequest userRequest) {

        String email = userRequest.getEmail();
        String phone = userRequest.getPhoneNumber();

        // 1. Check if Email is already taken
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body("Warning: This Email is already registered. Please use a different one.");
        }

        // 2. Check if Phone is already taken
        if (userRepository.existsByPhoneNumber(phone)) {
            return ResponseEntity.badRequest().body("Warning: This Phone Number is already registered. Please use a different one.");
        }

        System.out.println("New User Detected. Sending OTPs...");

        if (email != null && !email.isEmpty()) {
            otpService.sendOtp(email, "ACCOUNT_CREATION", "EMAIL");
        }

        if (phone != null && !phone.isEmpty()) {
            otpService.sendOtp(phone, "ACCOUNT_CREATION", "SMS");
        }

        return ResponseEntity.ok("Verification OTPs sent successfully to Email and Phone.");
    }

    // STEP 2: Verify OTPs & Save User
    @Operation(summary = "Registration Step 2: Verify OTPs & Create Account")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Account created successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid or Expired OTP")
    })
    @PostMapping("/create")
    public BankResponse createAccount(@RequestBody @Valid UserRequest userRequest) {

        // Double Security Check
        if (userRepository.existsByEmail(userRequest.getEmail()) ||
                userRepository.existsByPhoneNumber(userRequest.getPhoneNumber())) {
            return new BankResponse("409", "Account already exists with these details.", null);
        }

        // 1. Verify Email OTP (Extracted properly from userRequest)
        boolean isEmailVerified = otpService.verifyOtp(userRequest.getEmail(), userRequest.getEmailOtp(), "ACCOUNT_CREATION");
        if (!isEmailVerified) {
            return new BankResponse("400", "Invalid or Expired Email OTP.", null);
        }

        // 2. Verify Phone OTP (Extracted properly from userRequest)
        boolean isPhoneVerified = otpService.verifyOtp(userRequest.getPhoneNumber(), userRequest.getPhoneOtp(), "ACCOUNT_CREATION");
        if (!isPhoneVerified) {
            return new BankResponse("400", "Invalid or Expired Mobile OTP.", null);
        }

        // 3. SUCCESS: Save User to Database
        userRequest.setStatus("ACTIVE");

        // Note: Assuming your interface uses 'createAccount' or 'CreateUser'.
        // Adjust this method call to match exactly what is in your UserService interface.
        return userService.CreateUser(userRequest);
    }

    // =================================================================================
    // SECTION 2: SECURE TRANSACTIONS (SMS Verification Required)
    // =================================================================================

    @Operation(summary = "Send Transaction OTP", description = "Triggers SMS to registered phone")
    @PostMapping("/transaction/send-otp")
    public ResponseEntity<?> sendTransactionOtp(@RequestBody EnquiryRequest request) {

        if (request.getAccountNumber() == null || request.getAccountNumber().isEmpty()) {
            return ResponseEntity.badRequest().body("Account Number is required");
        }

        String phoneNumber = userRepository.getPhoneNumberByAccountNumber(request.getAccountNumber());

        if (phoneNumber == null) {
            return ResponseEntity.badRequest().body("Account not found. Cannot send OTP.");
        }

        otpService.sendOtp(phoneNumber, "TRANSACTION", "SMS");
        return ResponseEntity.ok("OTP sent to your registered mobile number.");
    }

    @Operation(summary = "Debit Money", description = "Requires OTP in header 'X-OTP'")
    @PostMapping("/debit")
    public BankResponse debitAmount(@RequestBody CreditDebitRequest request,
                                    @RequestHeader(value = "X-OTP", required = false) String otp) {

        if (otp == null || otp.isEmpty()) {
            return new BankResponse("401", "Missing OTP. Please request OTP first.", null);
        }

        String phoneNumber = userRepository.getPhoneNumberByAccountNumber(request.getAccountNumber());
        if (phoneNumber == null) {
            return new BankResponse("404", "Account not found.", null);
        }

        boolean isVerified = otpService.verifyOtp(phoneNumber, otp, "TRANSACTION");

        if (!isVerified) {
            return new BankResponse("403", "Invalid or Expired OTP. Transaction Denied.", null);
        }

        return userService.DebitAmount(request);
    }

    @Operation(summary = "Transfer Money", description = "Requires OTP in header 'X-OTP'")
    @PostMapping("/transfer")
    public BankResponse transferAmount(@RequestBody TransferRequest request,
                                       @RequestHeader(value = "X-OTP", required = false) String otp) {

        if (otp == null || otp.isEmpty()) {
            return new BankResponse("401", "Missing OTP.", null);
        }

        String phoneNumber = userRepository.getPhoneNumberByAccountNumber(request.getSenderAccountNumber());
        if (phoneNumber == null) {
            return new BankResponse("404", "Source account not found.", null);
        }

        boolean isVerified = otpService.verifyOtp(phoneNumber, otp, "TRANSACTION");

        if (!isVerified) {
            return new BankResponse("403", "Invalid or Expired OTP. Transfer Denied.", null);
        }

        return userService.transferAmount(request);
    }

    // =================================================================================
    // SECTION 3: STANDARD BANKING OPERATIONS (No OTP needed)
    // =================================================================================

    @Operation(summary = "Check Account Balance")
    @PostMapping("/balanceEnquiry")
    public ResponseEntity<BankResponse> balanceEnquiry(@RequestBody EnquiryRequest enquiryRequest) {

        String loggedInEmail = SecurityContextHolder.getContext().getAuthentication().getName();

        User requestedUser = userRepository.findByAccountNumber(enquiryRequest.getAccountNumber());

        if (requestedUser == null) {
            return ResponseEntity.badRequest().body(
                    new BankResponse("404", "Account does not exist.", null)
            );
        }


        if (!requestedUser.getEmail().equals(loggedInEmail)) {
            return ResponseEntity.status(403).body(
                    new BankResponse("403", "Warning: Access Denied. You can only view your own account balance.", null)
            );
        }

        // 5. If everything matches, proceed with the enquiry
        return ResponseEntity.ok(userService.balanceEnquiry(enquiryRequest));
    }

    @Operation(summary = "Check Account Holder Name")
    @PostMapping("/nameEnquiry")
    public String nameEnquiry(@RequestBody EnquiryRequest enquiryRequest) {
        return userService.nameEnquiry(enquiryRequest);
    }

    @Operation(summary = "Credit Money to Account")
    @PostMapping("/credit")
    public BankResponse creditAmount(@RequestBody CreditDebitRequest creditDebitRequest) {
        return userService.CreditAmount(creditDebitRequest);
    }

    @PostMapping("/test-sms")
    public String testSms(@RequestBody String phone) {
        smsService.sendOtp(phone, "123456");
        return "Check console for logs";
    }
}
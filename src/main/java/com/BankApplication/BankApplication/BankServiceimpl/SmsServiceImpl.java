package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.BankService.SmsService;
import com.BankApplication.BankApplication.dto.TransactionDto;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SmsServiceImpl implements SmsService {

    @Value("${twilio.account_sid}")
    private String accountSid;

    @Value("${twilio.auth_token}")
    private String authToken;

    @Value("${twilio.phone_number}")
    private String fromPhoneNumber;

    // Initialize the Twilio connection when the application starts
    @PostConstruct
    public void setup() {
        Twilio.init(accountSid, authToken);
    }

    @Override
    public String sendOtp(String phoneNumber, String otp) {
        try {
            // Twilio requires the E.164 format (e.g., +918269276060).
            // Since your OtpServiceImpl already adds "+91", we can use it directly.
            // If the input doesn't start with '+', we assume it's India (+91) for safety.
            String sendTo = phoneNumber.startsWith("+") ? phoneNumber : "+91" + phoneNumber;

            Message.creator(
                    new PhoneNumber(sendTo),        // To
                    new PhoneNumber(fromPhoneNumber), // From (Twilio Trial Number)
                    "Your Secure Bank OTP is: " + otp // Message Body
            ).create();

            System.out.println("Twilio OTP sent successfully to " + sendTo);
            return "OTP Sent Successfully";

        } catch (Exception e) {
            System.err.println("Error sending Twilio SMS: " + e.getMessage());
            return "Error sending OTP: " + e.getMessage();
        }
    }

    @Override
    public String sendSem(TransactionDto transactionDto) {
        // This sends a transaction alert SMS
        try {
            // NOTE: In a real app, 'transactionDto.getAccountNumber()' is an Account Number (1234567890),
            // NOT a phone number. You would usually fetch the User from DB first to get their phone.
            // For this testing code, we assume you are passing the phone number in that field temporarily.

            String userPhone = transactionDto.getAccountNumber();

            // Ensure valid format for Twilio
            if (userPhone != null && !userPhone.startsWith("+")) {
                userPhone = "+91" + userPhone;
            }

            String msgBody = "Bank Alert: " + transactionDto.getTransactionType() +
                    " of Rs." + transactionDto.getAmount() + " was successful.";

            Message.creator(
                    new PhoneNumber(userPhone),
                    new PhoneNumber(fromPhoneNumber),
                    msgBody
            ).create();

            return "Transaction SMS Sent";

        } catch (Exception e) {
            System.err.println("Error sending Twilio Alert: " + e.getMessage());
            return "Error sending SMS: " + e.getMessage();
        }
    }
}
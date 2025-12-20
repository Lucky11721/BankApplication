package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.BankService.EmailService;
import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.BankService.TransactionService;
import com.BankApplication.BankApplication.BankService.UserService;
import com.BankApplication.BankApplication.Entity.User;
import com.BankApplication.BankApplication.dto.*;
import com.BankApplication.BankApplication.repository.UserRepository;
import com.BankApplication.BankApplication.utils.AccountUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private OtpService otpService;

    @Override
    public BankResponse CreateUser(UserRequest userRequest) {
        // --- 1. SECURITY: Verify OTP First ---
        // We use the email from the request because the User ID doesn't exist yet.
        boolean isOtpValid = otpService.verifyOtp(userRequest.getEmail(), userRequest.getOtp(), "ACCOUNT_CREATION");

        if (!isOtpValid) {
            return BankResponse.builder()
                    .responsecode("400")
                    .responseMessage("Invalid or Expired OTP. Please verify your email first.")
                    .accountInfo(null)
                    .build();
        }

        // --- 2. Check if user already exists ---
        if (userRepository.existsByEmail(userRequest.getEmail())) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Account_exists)
                    .responseMessage(AccountUtils.Account_exists_message)
                    .accountInfo(null)
                    .build();
        }

        // --- 3. Create and Save User ---
        User newUser = User.builder()
                .firstName(userRequest.getFirstName())
                .lastName(userRequest.getLastName())
                .gender(userRequest.getGender())
                .address(userRequest.getAddress())
                .accountNumber(AccountUtils.generateAccountNumber())
                .accountBalance(BigDecimal.ZERO)
                .email(userRequest.getEmail())
                .phoneNumber(userRequest.getPhoneNumber())
                .status("ACTIVE")
                .build();

        User savedUser = userRepository.save(newUser);

        // --- 4. Send Welcome Email ---
        EmailDetails emailDetails = EmailDetails.builder()
                .recipient(savedUser.getEmail())
                .Subject("Account Creation Successful")
                .messageBody("Congratulations! Your Account has been successfully Created.\n" +
                        "Account Details:\n" +
                        "Account Name: " + savedUser.getFirstName() + " " + savedUser.getLastName() + "\n" +
                        "Account Number: " + savedUser.getAccountNumber())
                .build();

        emailService.sendEmailAlert(emailDetails);

        return BankResponse.builder()
                .responsecode(AccountUtils.Account_creation_succes)
                .responseMessage(AccountUtils.Account_creeation_message)
                .accountInfo(AccountInfo.builder()
                        .accountNumber(savedUser.getAccountNumber())
                        .accountBalance(savedUser.getAccountBalance())
                        .accountName(savedUser.getFirstName() + " " + savedUser.getLastName())
                        .build())
                .build();
    }

    @Override
    public BankResponse balanceEnquiry(EnquiryRequest enquiryRequest) {
        boolean isAccountExist = userRepository.existsByAccountNumber(enquiryRequest.getAccountNumber());
        if (!isAccountExist) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Account_not_exist_code)
                    .responseMessage(AccountUtils.Account_not_exitst_message)
                    .accountInfo(null)
                    .build();
        }
        User foundUser = userRepository.findByAccountNumber(enquiryRequest.getAccountNumber());
        return BankResponse.builder()
                .responsecode(AccountUtils.Account_found_code)
                .responseMessage(AccountUtils.Account_found_message)
                .accountInfo(AccountInfo.builder()
                        .accountBalance(foundUser.getAccountBalance())
                        .accountNumber(foundUser.getAccountNumber())
                        .accountName(foundUser.getFirstName() + " " + foundUser.getLastName())
                        .build())
                .build();
    }

    @Override
    public String nameEnquiry(EnquiryRequest enquiryRequest) {
        boolean isAccountExist = userRepository.existsByAccountNumber(enquiryRequest.getAccountNumber());
        if (!isAccountExist) {
            return AccountUtils.Account_not_exitst_message;
        }
        User foundUser = userRepository.findByAccountNumber(enquiryRequest.getAccountNumber());
        return foundUser.getFirstName() + " " + foundUser.getLastName();
    }

    @Override
    public BankResponse CreditAmount(CreditDebitRequest creditDebitRequest) {
        // NOTE: OTP is usually NOT required for receiving money (Credit), only for spending (Debit).

        boolean isAccountExist = userRepository.existsByAccountNumber(creditDebitRequest.getAccountNumber());
        if (!isAccountExist) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Account_not_exist_code)
                    .responseMessage(AccountUtils.Account_not_exitst_message)
                    .accountInfo(null)
                    .build();
        }

        User foundUser = userRepository.findByAccountNumber(creditDebitRequest.getAccountNumber());
        foundUser.setAccountBalance(foundUser.getAccountBalance().add(creditDebitRequest.getAmount()));
        userRepository.save(foundUser);

        // Save Transaction
        TransactionDto transactionDto = TransactionDto.builder()
                .accountNumber(foundUser.getAccountNumber())
                .transactionType("CREDIT")
                .amount(creditDebitRequest.getAmount())
                .build();
        transactionService.saveTransaction(transactionDto);

        return BankResponse.builder()
                .responsecode(AccountUtils.Credit_success_code)
                .responseMessage(AccountUtils.Credit_succes_mesage)
                .accountInfo(AccountInfo.builder()
                        .accountNumber(foundUser.getAccountNumber())
                        .accountName(foundUser.getFirstName() + " " + foundUser.getLastName())
                        .accountBalance(foundUser.getAccountBalance())
                        .build())
                .build();
    }

    @Override
    public BankResponse DebitAmount(CreditDebitRequest creditDebitRequest) {
        boolean isAccountExist = userRepository.existsByAccountNumber(creditDebitRequest.getAccountNumber());
        if (!isAccountExist) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Account_not_exist_code)
                    .responseMessage(AccountUtils.Account_not_exitst_message)
                    .accountInfo(null)
                    .build();
        }

        User foundUser = userRepository.findByAccountNumber(creditDebitRequest.getAccountNumber());

        // --- SECURITY: OTP VERIFICATION ---
        // We use the email associated with the Account Number
        boolean isOtpValid = otpService.verifyOtp(foundUser.getEmail(), creditDebitRequest.getOtp(), "TRANSACTION");
        if (!isOtpValid) {
            return BankResponse.builder()
                    .responsecode("400")
                    .responseMessage("Invalid OTP. Transaction failed.")
                    .accountInfo(null)
                    .build();
        }

        BigInteger availableBalance = foundUser.getAccountBalance().toBigInteger();
        BigInteger debitAmount = creditDebitRequest.getAmount().toBigInteger();

        if (availableBalance.intValue() < debitAmount.intValue()) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Insufficient_funds_code)
                    .responseMessage(AccountUtils.Insufficient_fund_message)
                    .accountInfo(null)
                    .build();
        } else {
            foundUser.setAccountBalance(foundUser.getAccountBalance().subtract(creditDebitRequest.getAmount()));
            userRepository.save(foundUser);

            TransactionDto transactionDto = TransactionDto.builder()
                    .accountNumber(foundUser.getAccountNumber())
                    .transactionType("DEBIT")
                    .amount(creditDebitRequest.getAmount())
                    .build();
            transactionService.saveTransaction(transactionDto);

            return BankResponse.builder()
                    .responsecode(AccountUtils.Dedit_success_code)
                    .responseMessage(AccountUtils.Dedit_succes_mesage)
                    .accountInfo(AccountInfo.builder()
                            .accountNumber(foundUser.getAccountNumber())
                            .accountName(foundUser.getFirstName() + " " + foundUser.getLastName())
                            .accountBalance(foundUser.getAccountBalance())
                            .build())
                    .build();
        }
    }

    @Override
    @Transactional
    public BankResponse transferAmount(TransferRequest transferRequest) {
        // 1. Validate Accounts
        boolean isReceiverExist = userRepository.existsByAccountNumber(transferRequest.getReceiverAccountNumber());
        boolean isSenderExist = userRepository.existsByAccountNumber(transferRequest.getSenderAccountNumber());

        if (!isReceiverExist) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Account_not_exist_code)
                    .responseMessage("Receiver " + AccountUtils.Account_not_exitst_message)
                    .build();
        }
        if (!isSenderExist) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Account_not_exist_code)
                    .responseMessage("Sender " + AccountUtils.Account_not_exitst_message)
                    .build();
        }

        User sender = userRepository.findByAccountNumber(transferRequest.getSenderAccountNumber());
        User receiver = userRepository.findByAccountNumber(transferRequest.getReceiverAccountNumber());

        // --- SECURITY: OTP VERIFICATION ---
        // Verify that the SENDER authorized this transfer
        boolean isOtpValid = otpService.verifyOtp(sender.getEmail(), transferRequest.getOtp(), "TRANSACTION");
        if (!isOtpValid) {
            return BankResponse.builder()
                    .responsecode("400")
                    .responseMessage("Invalid OTP. Transfer failed.")
                    .build();
        }

        // 2. Check Funds
        if (transferRequest.getAmount().compareTo(sender.getAccountBalance()) > 0) {
            return BankResponse.builder()
                    .responsecode(AccountUtils.Insufficient_funds_code)
                    .responseMessage(AccountUtils.Insufficient_fund_message)
                    .build();
        }

        // 3. Perform Transfer
        sender.setAccountBalance(sender.getAccountBalance().subtract(transferRequest.getAmount()));
        userRepository.save(sender);

        receiver.setAccountBalance(receiver.getAccountBalance().add(transferRequest.getAmount()));
        userRepository.save(receiver);

        // 4. Send Alerts
        EmailDetails debitAlert = EmailDetails.builder()
                .Subject("Debit Alert: Transfer")
                .recipient(sender.getEmail())
                .messageBody("You transferred " + transferRequest.getAmount() + " to " + receiver.getFirstName() + ". Current Balance: " + sender.getAccountBalance())
                .build();
        emailService.sendEmailAlert(debitAlert);

        EmailDetails creditAlert = EmailDetails.builder()
                .Subject("Credit Alert: Transfer")
                .recipient(receiver.getEmail())
                .messageBody("You received " + transferRequest.getAmount() + " from " + sender.getFirstName() + ". Current Balance: " + receiver.getAccountBalance())
                .build();
        emailService.sendEmailAlert(creditAlert);

        // 5. Save Transaction
        TransactionDto transactionDto = TransactionDto.builder()
                .accountNumber(sender.getAccountNumber())
                .transactionType("TRANSFER")
                .amount(transferRequest.getAmount())
                .build();
        transactionService.saveTransaction(transactionDto);

        return BankResponse.builder()
                .responsecode(AccountUtils.Transfer_Succesfull_code)
                .responseMessage(AccountUtils.Trans_Succesfull_message)
                .accountInfo(null)
                .build();
    }
}
package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.BankService.EmailService;
import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.BankService.TransactionService;
import com.BankApplication.BankApplication.BankService.UserService;
import com.BankApplication.BankApplication.Entity.User;
import com.BankApplication.BankApplication.dto.*;
import com.BankApplication.BankApplication.repository.UserRepository;
import com.BankApplication.BankApplication.roles.Roles;
import com.BankApplication.BankApplication.utils.AccountUtils;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;

@Service
@AllArgsConstructor
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Override
    public BankResponse CreateUser(UserRequest userRequest) {
        // --- 1. Check if user already exists ---
        if (userRepository.existsByEmail(userRequest.getEmail())) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Account_exists)
                    .responseMessage(AccountUtils.Account_exists_message)
                    .accountInfo(null)
                    .build();
        }

        // --- 2. Create and Save User ---
        User newUser = User.builder()
                .firstName(userRequest.getFirstName())
                .lastName(userRequest.getLastName())
                .gender(userRequest.getGender())
                .address(userRequest.getAddress())
                .accountNumber(AccountUtils.generateAccountNumber())
                .accountBalance(BigDecimal.ZERO)
                .email(userRequest.getEmail())
                .password(passwordEncoder.encode(userRequest.getPassword())) // Encrypt here!
                .phoneNumber(userRequest.getPhoneNumber())
                .status("ACTIVE")
                .roles(Roles.ROLE_USER) // Set default role
                .isNetBankingEnabled(false) // Bank must enable this later
                .build();

       User savedUser =  userRepository.save(newUser);

        // --- 3. Send Welcome Email ---
        EmailDetails emailDetails = EmailDetails.builder()
                .recipient(savedUser.getEmail())
                .subject("Account Creation Successful")
                .messageBody("Congratulations! Your Account has been successfully Created.\n" +
                        "Account Details:\n" +
                        "Account Name: " + savedUser.getFirstName() + " " + savedUser.getLastName() + "\n" +
                        "Account Number: " + savedUser.getAccountNumber())
                .build();

        emailService.sendEmailAlert(emailDetails);

        return BankResponse.builder()
                .responseCode(AccountUtils.Account_creation_succes)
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
                    .responseCode(AccountUtils.Account_not_exist_code)
                    .responseMessage(AccountUtils.Account_not_exitst_message)
                    .accountInfo(null)
                    .build();
        }
        User foundUser = userRepository.findByAccountNumber(enquiryRequest.getAccountNumber());
        return BankResponse.builder()
                .responseCode(AccountUtils.Account_found_code)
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
        boolean isAccountExist = userRepository.existsByAccountNumber(creditDebitRequest.getAccountNumber());
        if (!isAccountExist) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Account_not_exist_code)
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
                .responseCode(AccountUtils.Credit_success_code)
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
        // NOTE: Security/OTP check is handled by TransactionController before calling this!

        boolean isAccountExist = userRepository.existsByAccountNumber(creditDebitRequest.getAccountNumber());
        if (!isAccountExist) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Account_not_exist_code)
                    .responseMessage(AccountUtils.Account_not_exitst_message)
                    .accountInfo(null)
                    .build();
        }

        User foundUser = userRepository.findByAccountNumber(creditDebitRequest.getAccountNumber());
        BigInteger availableBalance = foundUser.getAccountBalance().toBigInteger();
        BigInteger debitAmount = creditDebitRequest.getAmount().toBigInteger();

        if (availableBalance.intValue() < debitAmount.intValue()) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Insufficient_funds_code)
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
                    .responseCode(AccountUtils.Dedit_success_code)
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
        // NOTE: Security/OTP check is handled by TransactionController before calling this!

        // 1. Validate Accounts
        boolean isReceiverExist = userRepository.existsByAccountNumber(transferRequest.getReceiverAccountNumber());
        boolean isSenderExist = userRepository.existsByAccountNumber(transferRequest.getSenderAccountNumber());

        if (!isReceiverExist) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Account_not_exist_code)
                    .responseMessage("Receiver " + AccountUtils.Account_not_exitst_message)
                    .build();
        }
        if (!isSenderExist) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Account_not_exist_code)
                    .responseMessage("Sender " + AccountUtils.Account_not_exitst_message)
                    .build();
        }

        User sender = userRepository.findByAccountNumber(transferRequest.getSenderAccountNumber());
        User receiver = userRepository.findByAccountNumber(transferRequest.getReceiverAccountNumber());

        // 2. Check Funds
        if (transferRequest.getAmount().compareTo(sender.getAccountBalance()) > 0) {
            return BankResponse.builder()
                    .responseCode(AccountUtils.Insufficient_funds_code)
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
                .subject("Debit Alert: Transfer")
                .recipient(sender.getEmail())
                .messageBody("You transferred " + transferRequest.getAmount() + " to " + receiver.getFirstName() + ". Current Balance: " + sender.getAccountBalance())
                .build();
        emailService.sendEmailAlert(debitAlert);

        EmailDetails creditAlert = EmailDetails.builder()
                .subject("Credit Alert: Transfer")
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
                .responseCode(AccountUtils.Transfer_Succesfull_code)
                .responseMessage(AccountUtils.Trans_Succesfull_message)
                .accountInfo(null)
                .build();
    }


}
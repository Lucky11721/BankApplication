package com.BankApplication.BankApplication.controller;

import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.BankService.TransactionService;
import com.BankApplication.BankApplication.BankServiceimpl.BankStatement;
import com.BankApplication.BankApplication.Entity.Transaction;
import com.BankApplication.BankApplication.dto.BankStatementRequest;
import com.BankApplication.BankApplication.dto.CreditDebitRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/bankStatement")
public class TransactionController {
    @Autowired
    public BankStatement bankStatement;

    @Autowired
    private OtpService otpService;

    @Autowired
    TransactionService transactionService;


    @PostMapping
    public List<Transaction> gettransactionList(@RequestBody BankStatementRequest request){

         List<Transaction> transactions = bankStatement.generateBankStatement(
                 request.getAccountNumber(),
                 request.getStartDate(),
                 request.getEndDate()
         );

         return transactions;
    }

    @PostMapping("/debit/send-otp")
    public ResponseEntity<?> sendDebitOtp(@RequestParam Long userId) {
        otpService.sendOtp(String.valueOf(userId), "TRANSACTION", "EMAIL");
        return ResponseEntity.ok("Transaction OTP sent");
    }


}

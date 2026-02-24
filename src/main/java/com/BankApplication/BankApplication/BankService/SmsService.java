package com.BankApplication.BankApplication.BankService;

import com.BankApplication.BankApplication.dto.TransactionDto;

public interface SmsService {

    String sendSem(TransactionDto transactionDto);
    String sendOtp(String phoneNumber , String otp);
}

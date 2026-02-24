package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.Entity.Transaction;
import com.BankApplication.BankApplication.repository.TransactionRepository;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Service
public class BankStatement {
    /**
    * retrieve list of transactions within a date range given an account number
    * generate a pdf file of transactions
    * send the file via email
    * */
    @Autowired
    private TransactionRepository transactionRepository;

    public List<Transaction> generateBankStatement(String accountNumber , String startDate , String endDate){

        LocalDate startDay = LocalDate.parse(startDate , DateTimeFormatter.ISO_DATE);
        LocalDate endDay = LocalDate.parse(endDate , DateTimeFormatter.ISO_DATE);

        // Define the inclusive boundaries for the LocalDateTime check:
        // Start: Midnight of the start day (inclusive)
        LocalDate startDateTime = LocalDate.from(startDay.atStartOfDay());

        // End: Just before midnight of the day *after* the end day (inclusive)
        // This is a robust way to include the very last nanosecond of the end day.
        LocalDate endDateTime = LocalDate.from(endDay.plusDays(1).atStartOfDay());

        // **2. Corrected Stream Filtering Logic**

        List<Transaction> transactionList = transactionRepository.findAll().stream()
                // Filter 1: Account Number
                .filter(transaction -> transaction.getAccountNumber().equals(accountNumber))
                // Filter 2: Date Range (Inclusive Start, Exclusive End for end boundary)
                .filter(transaction ->
                        !transaction.getCreatedAt().isBefore(startDateTime) // is on or after startDateTime (>=)
                                &&  transaction.getCreatedAt().isBefore(endDateTime)   // is before endDateTime (<)
                )
                .toList();


        return transactionList;
    }



}

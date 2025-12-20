package com.BankApplication.BankApplication.dto;


import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

@Builder
@Getter
@Setter
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TransactionDto {
    private String transactionType;
    private BigDecimal amount;
    private String accountNumber;
    private String status;
    private LocalDate createdAt;
}

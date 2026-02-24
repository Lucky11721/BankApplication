package com.BankApplication.BankApplication.dto;

import lombok.*;

@Data
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BankStatementRequest {
    private String accountNumber;
    private String startDate;
    private String endDate;
}

package com.BankApplication.BankApplication.dto;

import lombok.Data;

@Data
public class OtpSendRequest {
    private String email;
    private String phoneNumber;
}
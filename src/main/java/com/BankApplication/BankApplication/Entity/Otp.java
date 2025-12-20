package com.BankApplication.BankApplication.Entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Entity
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Otp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String identifier;
    private String otpHash;
    private String purpose;   // "ACCOUNT_CREATION", "LOGIN", "TRANSACTION"
    private LocalDateTime expiry;
    private int attempts;
    private boolean verified;
}

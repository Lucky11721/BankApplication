package com.BankApplication.BankApplication.repository;

import com.BankApplication.BankApplication.Entity.Otp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OptRepository extends JpaRepository<Otp, Long> {
    Optional<Otp> findTopByIdentifierAndPurposeAndVerifiedFalseOrderByExpiryDesc(String identifier, String purpose);

}

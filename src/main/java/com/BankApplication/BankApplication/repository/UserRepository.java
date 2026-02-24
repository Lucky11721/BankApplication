package com.BankApplication.BankApplication.repository;

import com.BankApplication.BankApplication.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Check for duplicates
    boolean existsByEmail(String email);
    boolean existsByPhoneNumber(String phoneNumber);

    Optional<User> findByEmail(String email);
    // Your other queries...
    boolean existsByAccountNumber(String accountNumber);
    User findByAccountNumber(String accountNumber);

    @Query("SELECT u.phoneNumber FROM User u WHERE u.accountNumber = :accountNumber")
    String getPhoneNumberByAccountNumber(@Param("accountNumber") String accountNumber);

    @Query("SELECT u.email FROM User u WHERE u.accountNumber = :accountNumber")
    String getEmailByAccountNumber(@Param("accountNumber") String accountNumber);
}
package com.BankApplication.BankApplication.repository;

import com.BankApplication.BankApplication.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param; // Import this for safety

public interface UserRepository extends JpaRepository<User, Long> {

    // Check if email exists
    Boolean existsByEmail(String email);

    // Check if account number exists
    boolean existsByAccountNumber(String accountNumber);

    // Find full User details by account number
    User findByAccountNumber(String accountNumber);

    // --- NEW: Custom Query to fetch ONLY the email ---
    // This is the most efficient way because it selects only one column, not the whole user.
    @Query("SELECT u.email FROM User u WHERE u.accountNumber = :accountNumber")
    String getEmailByAccountNumber(@Param("accountNumber") String accountNumber);
}
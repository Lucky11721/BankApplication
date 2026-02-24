package com.BankApplication.BankApplication.config;

import com.BankApplication.BankApplication.Entity.User;
import com.BankApplication.BankApplication.roles.Roles;
import com.BankApplication.BankApplication.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

@Configuration
public class DatabaseSetupConfig {

    @Bean
    public CommandLineRunner initDatabase(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {


            String adminEmail = "admin@bankapp.com";

            if (!userRepository.existsByEmail(adminEmail)) {
                User adminUser = User.builder()
                        .firstName("System")
                        .lastName("Admin")
                        .gender("N/A")
                        .address("Bank Headquarters")
                        .accountNumber("ADMIN00001")
                        .accountBalance(BigDecimal.ZERO)
                        .email(adminEmail)
                        .password(passwordEncoder.encode("AdminSecure123!"))
                        .phoneNumber("0000000000")
                        .roles(Roles.ROLE_BANK_ADMIN)
                        .status("ACTIVE")
                        .isNetBankingEnabled(true)
                        .build();

                userRepository.save(adminUser);
                System.out.println("✅ Hardcoded Bank Admin created successfully!");
            }
        };
    }
}
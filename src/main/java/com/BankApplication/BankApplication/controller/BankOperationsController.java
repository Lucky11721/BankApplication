package com.BankApplication.BankApplication.controller;

import com.BankApplication.BankApplication.Entity.User;
import com.BankApplication.BankApplication.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bank")
public class BankOperationsController {

    @Autowired
    private UserRepository userRepository;

    @PutMapping("/enable-netbanking/{email}")
    public ResponseEntity<String> enableNetBanking(@PathVariable String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return ResponseEntity.badRequest().body("User not found with the provided email.");
        }
        user.setNetBankingEnabled(true);
        userRepository.save(user);
        return ResponseEntity.ok("Net banking has been successfully enabled for " + email);
    }
}
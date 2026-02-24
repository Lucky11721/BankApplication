package com.BankApplication.BankApplication.controller;

import com.BankApplication.BankApplication.BankService.OtpService;
import com.BankApplication.BankApplication.dto.LoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private OtpService otpService;

    @Autowired
    private UserDetailsService customUserDetailsService;

    @PostMapping("/login")
    public ResponseEntity<String> initiateLogin(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        try {
            // 1. Verify the email and password
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
            );

            // 2. Check if the user has the Bank Admin role
            boolean isAdmin = authentication.getAuthorities().stream()
                    .anyMatch(grantedAuthority -> grantedAuthority.getAuthority().equals("ROLE_BANK_ADMIN"));

            if (isAdmin) {
                // 3. ADMIN FLOW: Bypass OTP and establish session immediately
                SecurityContextHolder.getContext().setAuthentication(authentication);

                HttpSession session = httpRequest.getSession(true);
                session.setAttribute(
                        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                        SecurityContextHolder.getContext()
                );

                return ResponseEntity.ok("Admin login successful. Session established. No OTP required.");
            } else {
                // 4. USER FLOW: Send OTP and wait for step 2
                otpService.sendOtp(request.getEmail(), "LOGIN", "EMAIL");
                return ResponseEntity.ok("Credentials verified. Please check your email for the OTP.");
            }

        } catch (BadCredentialsException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid email or password.");
        }
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<String> verifyOtp(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        boolean isOtpValid = otpService.verifyOtp(request.getEmail(), request.getOtp(), "LOGIN");

        if (!isOtpValid) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid, expired, or blocked OTP.");
        }

        UserDetails userDetails = customUserDetailsService.loadUserByUsername(request.getEmail());
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        HttpSession session = httpRequest.getSession(true);
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                SecurityContextHolder.getContext()
        );

        return ResponseEntity.ok("Login successful. Session established.");
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok("Logged out successfully.");
    }
}
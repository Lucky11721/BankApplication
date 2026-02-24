package com.BankApplication.BankApplication.BankServiceimpl;

import com.BankApplication.BankApplication.BankService.EmailService;

import com.BankApplication.BankApplication.Entity.User;
import com.BankApplication.BankApplication.dto.EmailDetails;
import com.BankApplication.BankApplication.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailServiceImpl implements EmailService {
    @Autowired
    private JavaMailSender javaMailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;
    @Autowired
    private UserRepository userRepository;

    @Override
    public void sendEmailAlert(EmailDetails emailDetails) {
       try{
           SimpleMailMessage simpleMailMessage = new SimpleMailMessage();
           simpleMailMessage.setFrom(senderEmail);
           simpleMailMessage.setTo(emailDetails.getRecipient());
           simpleMailMessage.setText(emailDetails.getMessageBody());
           simpleMailMessage.setSubject(emailDetails.getSubject());

     javaMailSender.send(simpleMailMessage);
           System.out.println("Mail sent Succesfully");
       }
       catch(Exception e){
           throw new RuntimeException(e);
       }
    }

    @Override
    public void sendOtpEmail(Long userId, String otp) {
        User user = userRepository.findById(userId).orElseThrow();
        String emailBody = "Dear " + user.getFirstName() + ",\n\n"
                + "Your OTP for account creation is: " + otp + "\n"
                + "This OTP is valid for 5 minutes.\n\n"
                + "If you did not request this, please ignore this message.\n\n"
                + "Regards,\n"
                + "Bank Application Team";

        EmailDetails details = new EmailDetails();
        details.setRecipient(user.getEmail());
        details.setSubject("OTP for Account Creation");
        details.setMessageBody(emailBody);

        // use your existing email send logic
        sendEmailAlert(details);
    }
}

package com.mcr.rental.auth.service;

import com.sendgrid.*;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class EmailService {

    @Value("${sendgrid.api-key}")
    private String sendGridApiKey;

    @Value("${sendgrid.from-email}")
    private String fromEmail;

    @Value("${app.base-url}")
    private String baseUrl;

    public void sendVerificationEmail(String toEmail, String name, String token) {
        String verifyUrl = baseUrl + "/verify-email?token=" + token;

        String htmlContent = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
              <div style="background-color: #1976d2; padding: 24px; text-align: center;">
                <h1 style="color: white; margin: 0;">MCR Car Rental</h1>
              </div>
              <div style="padding: 32px; background-color: #f9f9f9;">
                <h2 style="color: #333;">Welcome, %s!</h2>
                <p style="color: #555; font-size: 16px;">
                  Thank you for registering with MCR Car Rental. Please verify your email address to activate your account.
                </p>
                <div style="text-align: center; margin: 32px 0;">
                  <a href="%s"
                     style="background-color: #1976d2; color: white; padding: 14px 32px;
                            text-decoration: none; border-radius: 6px; font-size: 16px; font-weight: bold;">
                    Verify Email Address
                  </a>
                </div>
                <p style="color: #888; font-size: 14px;">
                  This link expires in 24 hours. If you did not create this account, you can safely ignore this email.
                </p>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(name.isBlank() ? "there" : name, verifyUrl);

        Email from    = new Email(fromEmail, "MCR Car Rental");
        Email to      = new Email(toEmail);
        Content content = new Content("text/html", htmlContent);
        Mail mail     = new Mail(from, "Verify your MCR Car Rental account", to, content);

        SendGrid sg = new SendGrid(sendGridApiKey);
        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            Response response = sg.api(request);
            System.out.println("SendGrid status: " + response.getStatusCode());
        } catch (IOException e) {
            System.err.println("Failed to send verification email: " + e.getMessage());
        }
    }
}
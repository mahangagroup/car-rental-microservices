package com.mcr.rental.auth.service;

import com.sendgrid.*;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

@Service
public class EmailService {

    @Value("${sendgrid.api-key}")
    private String sendGridApiKey;

    @Value("${sendgrid.from-email}")
    private String fromEmail;

    @Value("${sendgrid.support-email:support@mcrcarrental.com}")
    private String supportEmail;

    @Value("${app.base-url}")
    private String baseUrl;

    // -----------------------------------------------------------------------
    // Registration verification email
    // -----------------------------------------------------------------------
    public void sendVerificationEmail(String toEmail, String name, String token) {
        String verifyUrl = baseUrl + "/verify-email?token=" + token;
        String html = """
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
                  <a href="%s" style="background-color: #1976d2; color: white; padding: 14px 32px;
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

        sendEmail(toEmail, "Verify your MCR Car Rental account", html);
    }

    // -----------------------------------------------------------------------
    // Password reset OTP email
    // -----------------------------------------------------------------------
    public void sendPasswordResetEmail(String toEmail, String name, String otp) {
        String html = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
              <div style="background-color: #1976d2; padding: 24px; text-align: center;">
                <h1 style="color: white; margin: 0;">MCR Car Rental</h1>
              </div>
              <div style="padding: 32px; background-color: #f9f9f9;">
                <h2 style="color: #333;">Password Reset Request</h2>
                <p style="color: #555; font-size: 16px;">
                  Hi %s, use the code below to reset your password. It expires in <strong>10 minutes</strong>.
                </p>
                <div style="text-align: center; margin: 32px 0;">
                  <div style="display: inline-block; background: #1976d2; color: white;
                       font-size: 36px; font-weight: bold; letter-spacing: 10px;
                       padding: 16px 32px; border-radius: 8px;">
                    %s
                  </div>
                </div>
                <p style="color: #888; font-size: 14px;">
                  If you did not request a password reset, you can safely ignore this email.
                  Your password will not be changed unless you enter this code.
                </p>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(name.isBlank() ? "there" : name, otp);

        sendEmail(toEmail, "Your MCR Car Rental password reset code", html);
    }

    // -----------------------------------------------------------------------
    // Delegate invite email
    // -----------------------------------------------------------------------
    public void sendDelegateInviteEmail(String toEmail, String token, List<String> roles) {
        String acceptUrl  = baseUrl + "/accept-invite?token=" + token;
        String roleLabels = roles.contains("DELEGATE_FINANCIAL")
            ? "Delegate Manager + Financial Access"
            : "Delegate Manager";

        String html = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
              <div style="background-color: #1976d2; padding: 24px; text-align: center;">
                <h1 style="color: white; margin: 0;">MCR Car Rental</h1>
              </div>
              <div style="padding: 32px; background-color: #f9f9f9;">
                <h2 style="color: #333;">You've been invited as a Delegate</h2>
                <p style="color: #555; font-size: 16px;">
                  You have been granted <strong>%s</strong> access to the MCR Car Rental management platform.
                </p>
                <div style="text-align: center; margin: 32px 0;">
                  <a href="%s" style="background-color: #1976d2; color: white; padding: 14px 32px;
                     text-decoration: none; border-radius: 6px; font-size: 16px; font-weight: bold;">
                    Accept Invite
                  </a>
                </div>
                <p style="color: #888; font-size: 14px;">
                  If you did not expect this invitation, you can safely ignore this email.
                </p>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(roleLabels, acceptUrl);

        sendEmail(toEmail, "You've been invited to MCR Car Rental as a Delegate", html);
    }

    // -----------------------------------------------------------------------
    // Agent escalation notification email (sent to support team)
    // -----------------------------------------------------------------------
    public void sendAgentEscalationEmail(String customerName, String customerPhone,
                                          String customerEmail, String issue,
                                          String conversation, String userId) {
        String html = """
            <div style="font-family: Arial, sans-serif; max-width: 700px; margin: 0 auto;">
              <div style="background-color: #d32f2f; padding: 20px; text-align: center;">
                <h1 style="color: white; margin: 0;">⚠️ Customer Escalation Request</h1>
              </div>
              <div style="padding: 24px; background-color: #f9f9f9;">
                <h2 style="color: #333; margin-top: 0;">Customer Details</h2>
                <table style="width: 100%%; border-collapse: collapse;">
                  <tr><td style="padding: 8px; font-weight: bold; width: 140px;">Name:</td><td style="padding: 8px;">%s</td></tr>
                  <tr style="background:#eee;"><td style="padding: 8px; font-weight: bold;">Phone (SMS):</td><td style="padding: 8px;"><strong>%s</strong></td></tr>
                  <tr><td style="padding: 8px; font-weight: bold;">Email:</td><td style="padding: 8px;">%s</td></tr>
                  <tr style="background:#eee;"><td style="padding: 8px; font-weight: bold;">User ID:</td><td style="padding: 8px;">%s</td></tr>
                </table>

                <h2 style="color: #333;">Issue Reported</h2>
                <div style="padding: 12px; background: white; border-left: 4px solid #d32f2f; border-radius: 4px;">
                  <p style="margin: 0; color: #555;">%s</p>
                </div>

                <h2 style="color: #333;">Chat Conversation</h2>
                <div style="padding: 12px; background: white; border: 1px solid #ddd; border-radius: 4px; max-height: 400px; overflow-y: auto;">
                  <pre style="white-space: pre-wrap; font-family: Arial, sans-serif; font-size: 13px; color: #555; margin: 0;">%s</pre>
                </div>

                <div style="margin-top: 24px; padding: 16px; background: #fff3e0; border-radius: 8px;">
                  <strong>Action Required:</strong> Please text the customer at <strong>%s</strong> to follow up on their issue.
                </div>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental Support System
              </div>
            </div>
            """.formatted(
                customerName, customerPhone, customerEmail, userId,
                issue, conversation, customerPhone
            );

        sendEmail(supportEmail, "🚨 Agent Escalation: " + customerName + " needs help", html);
    }

    // -----------------------------------------------------------------------
    // Shared send helper
    // -----------------------------------------------------------------------
    private void sendEmail(String toEmail, String subject, String htmlContent) {
        Email from      = new Email(fromEmail, "MCR Car Rental");
        Email to        = new Email(toEmail);
        Content content = new Content("text/html", htmlContent);
        Mail mail       = new Mail(from, subject, to, content);

        SendGrid sg     = new SendGrid(sendGridApiKey);
        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            Response response = sg.api(request);
            System.out.println("SendGrid [" + subject + "] status: " + response.getStatusCode());
        } catch (IOException e) {
            System.err.println("Failed to send email [" + subject + "]: " + e.getMessage());
        }
    }
}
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

    @Value("${sendgrid.support-email:support@drivemcr.com}")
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
    // Welcome email — sent after email verification
    // -----------------------------------------------------------------------
    public void sendWelcomeEmail(String toEmail, String name) {
        String html = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
              <div style="background-color: #1976d2; padding: 24px; text-align: center;">
                <h1 style="color: white; margin: 0;">MCR Car Rental</h1>
              </div>
              <div style="padding: 32px; background-color: #f9f9f9;">
                <h2 style="color: #2e7d32;">✅ Welcome to MCR Car Rental!</h2>
                <p style="color: #555; font-size: 16px;">
                  Hi %s! Your email has been verified and your account is ready to use.
                  You can now browse our fleet and make your first booking.
                </p>
                <div style="text-align: center; margin: 32px 0;">
                  <a href="%s" style="background-color: #1976d2; color: white; padding: 14px 32px;
                     text-decoration: none; border-radius: 6px; font-size: 16px; font-weight: bold;">
                    Browse Vehicles
                  </a>
                </div>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(name.isBlank() ? "there" : name, baseUrl);
        sendEmail(toEmail, "Welcome to MCR Car Rental! 🚗", html);
    }

    // -----------------------------------------------------------------------
    // New user registration notification — sent to admin
    // -----------------------------------------------------------------------
    public void sendNewUserNotification(String customerName, String customerEmail,
                                         String customerPhone, String riskBucket,
                                         String notes) {
        String riskColor = "LOW".equals(riskBucket) ? "#2e7d32" :
                           "HIGH".equals(riskBucket) ? "#d32f2f" : "#e65100";
        String html = """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto;">
              <div style="background-color: #1976d2; padding: 24px; text-align: center;">
                <h1 style="color: white; margin: 0;">MCR Car Rental</h1>
              </div>
              <div style="padding: 32px; background-color: #f9f9f9;">
                <h2 style="color: #333;">🆕 New Customer Registration</h2>
                <p style="color: #555;">A new customer has registered on drivemcr.com.</p>
                <div style="background: white; border-radius: 8px; padding: 20px; margin: 20px 0; border: 1px solid #ddd;">
                  <table style="width: 100%%; border-collapse: collapse;">
                    <tr><td style="padding: 8px; color: #888; width: 140px;">Name</td><td style="padding: 8px; font-weight: bold;">%s</td></tr>
                    <tr style="background: #f5f5f5;"><td style="padding: 8px; color: #888;">Email</td><td style="padding: 8px;">%s</td></tr>
                    <tr><td style="padding: 8px; color: #888;">Phone</td><td style="padding: 8px;">%s</td></tr>
                    <tr style="background: #f5f5f5;"><td style="padding: 8px; color: #888;">Risk Level</td>
                      <td style="padding: 8px; font-weight: bold; color: %s;">%s</td></tr>
                    <tr><td style="padding: 8px; color: #888;">Notes</td><td style="padding: 8px; font-size: 13px;">%s</td></tr>
                  </table>
                </div>
                <div style="text-align: center; margin: 24px 0;">
                  <a href="%s/admin" style="background-color: #1976d2; color: white; padding: 12px 28px;
                     text-decoration: none; border-radius: 6px; font-size: 15px; font-weight: bold;">
                    View in Admin Dashboard
                  </a>
                </div>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                customerName.isBlank() ? "N/A" : customerName,
                customerEmail,
                customerPhone.isBlank() ? "N/A" : customerPhone,
                riskColor, riskBucket,
                notes != null ? notes : "No notes",
                baseUrl);
        sendEmail(supportEmail, "🆕 New Customer Registration: " + customerEmail, html);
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
                <div style="padding: 12px; background: white; border: 1px solid #ddd; border-radius: 4px;">
                  <pre style="white-space: pre-wrap; font-family: Arial, sans-serif; font-size: 13px; color: #555; margin: 0;">%s</pre>
                </div>
                <div style="margin-top: 24px; padding: 16px; background: #fff3e0; border-radius: 8px;">
                  <strong>Action Required:</strong> Please text the customer at <strong>%s</strong> to follow up.
                </div>
              </div>
              <div style="padding: 16px; text-align: center; color: #aaa; font-size: 12px;">
                © 2026 MCR Car Rental Support System
              </div>
            </div>
            """.formatted(
                customerName, customerPhone, customerEmail, userId,
                issue, conversation, customerPhone);
        sendEmail(supportEmail, "🚨 Agent Escalation: " + customerName + " needs help", html);
    }

    // -----------------------------------------------------------------------
    // Shared send helper
    // -----------------------------------------------------------------------
    private void sendEmail(String toEmail, String subject, String htmlContent) {
        if (toEmail == null || toEmail.isBlank()) return;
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
    public void sendContactForm(String fromName, String fromEmail, String message) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1565C0;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;font-size:22px;">MCR Car Rental</h1>
                <p style="color:rgba(255,255,255,0.85);margin:6px 0 0;">New Contact Form Submission</p>
              </div>
              <div style="padding:24px;">
                <table style="width:100%;border-collapse:collapse;">
                  <tr><td style="padding:8px 0;color:#666;width:120px;">From</td>
                      <td style="padding:8px 0;font-weight:700;">%s</td></tr>
                  <tr><td style="padding:8px 0;color:#666;">Email</td>
                      <td style="padding:8px 0;"><a href="mailto:%s">%s</a></td></tr>
                </table>
                <div style="margin-top:16px;padding:16px;background:#f5f5f5;border-radius:8px;
                            border-left:4px solid #1565C0;">
                  <p style="margin:0;font-weight:700;color:#333;margin-bottom:8px;">Message:</p>
                  <p style="margin:0;color:#444;line-height:1.7;white-space:pre-wrap;">%s</p>
                </div>
                <p style="margin-top:16px;">
                  <a href="mailto:%s?subject=Re: Your MCR Car Rental inquiry"
                     style="background:#1565C0;color:white;padding:10px 20px;text-decoration:none;
                            border-radius:6px;font-weight:700;">
                    Reply to %s
                  </a>
                </p>
              </div>
            </div>
            """.formatted(fromName, fromEmail, fromEmail, message, fromEmail, fromName);

        sendEmail(supportEmail, "New Contact Form: " + fromName + " <" + fromEmail + ">", html);
    }


    // ── 24hr / 72hr unverified follow-up ─────────────────────────────────
    public void sendVerificationFollowUp(String toEmail, String name, String token, String type) {
        String verifyUrl = baseUrl + "/verify-email?token=" + token;
        boolean is72h    = "72h".equals(type);
        String subject   = is72h
            ? "⏰ Final reminder — please verify your MCR account"
            : "⏰ Don't forget — verify your MCR Car Rental account";
        String urgency   = is72h
            ? "<p style=\'color:#d32f2f;font-weight:700;\'>This is our final reminder. Unverified accounts may be removed after 7 days.</p>"
            : "<p>You\'re almost there — just one click to activate your account.</p>";
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:28px;">
                <h2>Hi %s, your account is waiting!</h2>
                %s
                <p>Please verify your email to access MCR Car Rental and book your first vehicle.</p>
                <div style="text-align:center;margin:28px 0;">
                  <a href="%s" style="background:#1976d2;color:white;padding:14px 32px;
                     text-decoration:none;border-radius:8px;font-weight:700;font-size:16px;">
                    Verify My Email
                  </a>
                </div>
                <p style="color:#666;font-size:13px;">
                  Having trouble? Reply to this email and we will help you get set up.
                </p>
              </div>
            </div>
            """.formatted(name != null ? name : "there", urgency, verifyUrl);
        sendEmail(toEmail, subject, html);
    }

    // ── DL expiry warning ─────────────────────────────────────────────────
    public void sendDlExpiryWarning(String toEmail, String name, String expiryDate) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#e65100;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:28px;">
                <h2 style="color:#e65100;">Your Driver License Is Expiring Soon</h2>
                <p>Hi %s, your driver license expires on <strong>%s</strong>.</p>
                <p>Please renew it and upload the updated copy to continue booking.</p>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/profile" style="background:#e65100;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:8px;font-weight:700;">Update My License</a>
                </div>
              </div>
            </div>
            """.formatted(name != null ? name : "there", expiryDate, baseUrl);
        sendEmail(toEmail, "Your driver license is expiring — MCR Car Rental", html);
    }

    // ── DL expired notice ─────────────────────────────────────────────────
    public void sendDlExpiredNotice(String toEmail, String name) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#d32f2f;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:28px;">
                <h2 style="color:#d32f2f;">Your Driver License Has Expired</h2>
                <p>Hi %s, your driver license has expired and booking access has been suspended.</p>
                <p>Please renew your license and upload the new copy in your profile.</p>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/profile" style="background:#1976d2;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:8px;font-weight:700;">Upload New License</a>
                </div>
              </div>
            </div>
            """.formatted(name != null ? name : "there", baseUrl);
        sendEmail(toEmail, "Booking suspended — expired driver license — MCR Car Rental", html);
    }

    // ── Stale pending DL alert to admin ───────────────────────────────────
    public void sendStaleDlAlert(int count) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#f57c00;padding:20px;text-align:center;">
                <h2 style="color:white;margin:0;">DL Reviews Pending Action</h2>
              </div>
              <div style="padding:24px;">
                <p><strong>%d driver license submission(s)</strong> have been waiting for review
                   for more than 48 hours.</p>
                <div style="text-align:center;margin:20px 0;">
                  <a href="%s/admin" style="background:#f57c00;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:8px;font-weight:700;">Review Pending DLs</a>
                </div>
              </div>
            </div>
            """.formatted(count, baseUrl);
        sendEmail(supportEmail, count + " DL review(s) pending > 48hrs — MCR", html);
    }


}

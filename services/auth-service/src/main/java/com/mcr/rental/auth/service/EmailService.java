
    // -----------------------------------------------------------------------
    // New user registration notification — sent to admin
    // -----------------------------------------------------------------------
    public void sendNewUserNotification(String customerName, String customerEmail,
                                         String customerPhone, String riskBucket,
                                         String notes) {
        String riskColor = "LOW".equals(riskBucket) ? "#2e7d32" :
                           "HIGH".equals(riskBucket) ? "#d32f2f" : "#e65100";
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#333;">🆕 New Customer Registration</h2>
                <p style="color:#555;">A new customer has registered on drivemcr.com.</p>
                <div style="background:white;border-radius:8px;padding:20px;margin:20px 0;border:1px solid #ddd;">
                  <table style="width:100%%;border-collapse:collapse;">
                    <tr><td style="padding:8px;color:#888;width:140px;">Name</td><td style="padding:8px;font-weight:bold;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Email</td><td style="padding:8px;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Phone</td><td style="padding:8px;">%s</td></tr>
                    <tr style="background:#f5f5f5;"><td style="padding:8px;color:#888;">Risk Level</td>
                      <td style="padding:8px;font-weight:bold;color:%s;">%s</td></tr>
                    <tr><td style="padding:8px;color:#888;">Notes</td><td style="padding:8px;font-size:13px;">%s</td></tr>
                  </table>
                </div>
                <div style="text-align:center;margin:24px 0;">
                  <a href="%s/admin" style="background:#1976d2;color:white;padding:12px 28px;
                     text-decoration:none;border-radius:6px;font-size:15px;font-weight:bold;">
                    View in Admin Dashboard
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(
                customerName.isBlank() ? "N/A" : customerName,
                customerEmail, customerPhone.isBlank() ? "N/A" : customerPhone,
                riskColor, riskBucket,
                notes != null ? notes : "No notes",
                baseUrl);
        sendEmail(supportEmail, "🆕 New Customer Registration: " + customerEmail, html);
    }

    // -----------------------------------------------------------------------
    // Welcome email — sent to customer after email verification
    // -----------------------------------------------------------------------
    public void sendWelcomeEmail(String toEmail, String name) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;">
              <div style="background:#1976d2;padding:24px;text-align:center;">
                <h1 style="color:white;margin:0;">MCR Car Rental</h1>
              </div>
              <div style="padding:32px;background:#f9f9f9;">
                <h2 style="color:#2e7d32;">✅ Welcome to MCR Car Rental!</h2>
                <p style="color:#555;font-size:16px;">
                  Hi %s! Your email has been verified and your account is ready to use.
                </p>
                <p style="color:#555;">You can now browse our fleet and make your first booking.</p>
                <div style="text-align:center;margin:32px 0;">
                  <a href="%s" style="background:#1976d2;color:white;padding:14px 32px;
                     text-decoration:none;border-radius:6px;font-size:16px;font-weight:bold;">
                    Browse Vehicles
                  </a>
                </div>
              </div>
              <div style="padding:16px;text-align:center;color:#aaa;font-size:12px;">
                © 2026 MCR Car Rental. All rights reserved.
              </div>
            </div>
            """.formatted(name.isBlank() ? "there" : name, baseUrl);
        sendEmail(toEmail, "Welcome to MCR Car Rental! 🚗", html);
    }
}

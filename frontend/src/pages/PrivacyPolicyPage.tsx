import React from "react";
import { Box, Typography, Paper, Stack, Divider } from "@mui/material";

const PrivacyPolicyPage: React.FC = () => {
  return (
    <Box maxWidth={800} mx="auto" py={4}>
      <Paper sx={{ p: { xs: 3, md: 5 }, borderRadius: 3 }}>
        <Typography variant="h4" fontWeight={700} mb={1}>Privacy Policy</Typography>
        <Typography variant="body2" color="text.secondary" mb={3}>
          Last updated: April 2, 2026
        </Typography>
        <Divider sx={{ mb: 3 }} />

        <Stack spacing={3}>
          <Section title="1. Information We Collect">
            We collect personal information you provide during registration, including your full name,
            email address, phone number, date of birth, and driver's license number. We also collect
            background check data including driving history and criminal history records obtained
            through authorized third-party screening services. Payment information is processed
            securely through Stripe and is never stored on our servers.
          </Section>

          <Section title="2. Background Check & Risk Assessment">
            By registering with MCR Car Rental, you authorize us to conduct a background check on
            your behalf. This check may include a review of your driving history, criminal records,
            and other relevant public records. The results are used solely to determine your rental
            eligibility and required security deposit amount. Your risk score is stored securely and
            is not shared with third parties except as required by law. Accounts flagged as
            high-risk (score 6) will be subject to manual admin review before bookings are permitted.
          </Section>

          <Section title="3. How We Use Your Information">
            We use your personal information to process bookings, verify your identity, conduct
            background checks, communicate with you about your rentals, process payments and
            deposits, and improve our services. We do not sell your personal information to
            third parties.
          </Section>

          <Section title="4. Data Sharing">
            We may share your information with our background check provider to conduct screening,
            Stripe for payment processing, law enforcement or regulatory authorities if required
            by law, and service providers who assist us in operating our platform under strict
            confidentiality agreements.
          </Section>

          <Section title="5. Data Security">
            We implement industry-standard security measures including encryption in transit and
            at rest, JWT-based authentication, and role-based access controls. However, no method
            of transmission over the internet is 100% secure. We encourage you to use a strong
            password and to notify us immediately of any unauthorized access.
          </Section>

          <Section title="6. Data Retention">
            We retain your personal data for as long as your account is active or as needed to
            provide our services. You may request deletion of your account and associated data
            by contacting us at privacy@mcrcarrental.com. Background check records may be retained
            for up to 7 years as required by applicable law.
          </Section>

          <Section title="7. Your Rights">
            You have the right to access, correct, or delete your personal data. You may also
            request a copy of the data we hold about you or object to certain processing activities.
            To exercise these rights, contact us at privacy@mcrcarrental.com.
          </Section>

          <Section title="8. Cookies">
            Our platform uses session tokens and local storage for authentication purposes only.
            We do not use tracking cookies or advertising cookies.
          </Section>

          <Section title="9. Changes to This Policy">
            We may update this Privacy Policy from time to time. We will notify you of significant
            changes by email or by displaying a notice on our platform. Continued use of our
            services after changes are posted constitutes your acceptance of the updated policy.
          </Section>

          <Section title="10. Contact Us">
            If you have questions about this Privacy Policy, please contact us at:
            {"\n"}MCR Car Rental · privacy@mcrcarrental.com
          </Section>
        </Stack>
      </Paper>
    </Box>
  );
};

const Section: React.FC<{ title: string; children: React.ReactNode }> = ({ title, children }) => (
  <Box>
    <Typography variant="h6" fontWeight={600} mb={1}>{title}</Typography>
    <Typography variant="body2" color="text.secondary" sx={{ lineHeight: 1.8, whiteSpace: "pre-line" }}>
      {children}
    </Typography>
  </Box>
);

export default PrivacyPolicyPage;
import React from "react";
import { Box, Typography, Paper, Stack, Divider } from "@mui/material";

const TermsPage: React.FC = () => {
  return (
    <Box maxWidth={800} mx="auto" py={4}>
      <Paper sx={{ p: { xs: 3, md: 5 }, borderRadius: 3 }}>
        <Typography variant="h4" fontWeight={700} mb={1}>Terms & Conditions</Typography>
        <Typography variant="body2" color="text.secondary" mb={3}>
          Last updated: April 2, 2026
        </Typography>
        <Divider sx={{ mb: 3 }} />

        <Stack spacing={3}>
          <Section title="1. Acceptance of Terms">
            By registering for or using MCR Car Rental services, you agree to be bound by these
            Terms and Conditions. If you do not agree to these terms, you may not use our services.
            We reserve the right to update these terms at any time with notice provided via email
            or on our platform.
          </Section>

          <Section title="2. Eligibility">
            To rent a vehicle through MCR Car Rental, you must be at least 18 years of age, hold
            a valid driver's license, pass our background screening process, and provide valid
            payment information. Accounts flagged during background screening may be restricted
            from making bookings pending admin review.
          </Section>

          <Section title="3. Background Check Authorization">
            By creating an account, you expressly authorize MCR Car Rental and its designated
            screening partner to obtain a consumer report including but not limited to your
            driving history and criminal background records. This authorization is made in
            accordance with the Fair Credit Reporting Act (FCRA) and applicable state laws.
            The results may affect your ability to rent vehicles and the deposit amount required.
          </Section>

          <Section title="4. Security Deposits">
            A security deposit is required for all bookings. The deposit amount is determined
            by your risk score assigned during the background check process:
            {"\n\n"}• Low Risk (Score 1–2): $100.00
            {"\n"}• Medium Risk (Score 3–4): $200.00
            {"\n"}• High Risk (Score 5): $300.00
            {"\n"}• Critical Risk (Score 6): Booking restricted pending review
            {"\n\n"}Deposits are held during the rental period and refunded within 5–10 business
            days after the vehicle is returned in satisfactory condition.
          </Section>

          <Section title="5. Bookings & Cancellations">
            Bookings are confirmed upon successful payment of the security deposit. Cancellations
            made more than 48 hours before the rental start date will receive a full deposit refund.
            Cancellations within 48 hours of the rental start date may be subject to a cancellation
            fee of up to 50% of the deposit. No-shows forfeit the full deposit.
          </Section>

          <Section title="6. Vehicle Use">
            Vehicles must be used in accordance with all applicable laws and regulations. You agree
            not to use the vehicle for illegal purposes, off-road driving (unless specifically
            authorized), subletting or commercial use, or transporting hazardous materials.
            Any damage caused during the rental period beyond normal wear and tear is the
            renter's responsibility.
          </Section>

          <Section title="7. Payments">
            All payments are processed securely through Stripe. By providing payment information,
            you authorize us to charge the applicable deposit and rental fees. MCR Car Rental does
            not store card details on its servers. Disputes regarding charges must be raised within
            30 days of the transaction.
          </Section>

          <Section title="8. Liability">
            MCR Car Rental is not liable for any indirect, incidental, or consequential damages
            arising from the use of our vehicles or services. Our total liability to you for any
            claim arising from these terms shall not exceed the amount you paid for the specific
            rental in dispute.
          </Section>

          <Section title="9. Termination">
            We reserve the right to suspend or terminate your account at any time for violation
            of these terms, fraudulent activity, or failure to comply with our policies. Upon
            termination, any pending bookings may be cancelled and deposits refunded at our
            discretion.
          </Section>

          <Section title="10. Governing Law">
            These Terms and Conditions are governed by the laws of the State of Texas, United
            States. Any disputes shall be resolved through binding arbitration in accordance
            with the rules of the American Arbitration Association.
          </Section>

          <Section title="11. Contact">
            For questions regarding these Terms and Conditions, contact us at:
            {"\n"}MCR Car Rental · legal@mcrcarrental.com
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

export default TermsPage;
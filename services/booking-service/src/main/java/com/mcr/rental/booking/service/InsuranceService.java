package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.InsurancePlan;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class InsuranceService {

    // -----------------------------------------------------------------------
    // GET plans from both providers for a given number of rental days
    // TODO: Replace stub responses with live API calls once credentials available
    // -----------------------------------------------------------------------
    public List<InsurancePlan> getAllPlans(int rentalDays) {
        List<InsurancePlan> bonzahPlans = getBonzahPlans(rentalDays);
        List<InsurancePlan> surePlans   = getSurePlans(rentalDays);

        return java.util.stream.Stream.concat(
            bonzahPlans.stream(),
            surePlans.stream()
        ).collect(java.util.stream.Collectors.toList());
    }

    // -----------------------------------------------------------------------
    // Bonzah plans (stubbed)
    // Live API: https://api.bonzah.com — replace stub when API key available
    // -----------------------------------------------------------------------
    private List<InsurancePlan> getBonzahPlans(int days) {
        double basicRate    = 9.99;
        double standardRate = 15.99;
        double premiumRate  = 21.99;

        return List.of(
            new InsurancePlan(
                "bonzah_basic",
                "BONZAH",
                "Basic Protection",
                "Covers collision and comprehensive damage up to $25,000.",
                basicRate,
                Math.round(basicRate * days * 100.0) / 100.0,
                "$25,000",
                "$500",
                false
            ),
            new InsurancePlan(
                "bonzah_standard",
                "BONZAH",
                "Standard Protection",
                "Collision, comprehensive, and liability coverage up to $35,000.",
                standardRate,
                Math.round(standardRate * days * 100.0) / 100.0,
                "$35,000",
                "$250",
                true
            ),
            new InsurancePlan(
                "bonzah_premium",
                "BONZAH",
                "Premium Protection",
                "Full coverage including roadside assistance and zero deductible.",
                premiumRate,
                Math.round(premiumRate * days * 100.0) / 100.0,
                "$50,000",
                "None",
                false
            )
        );
    }

    // -----------------------------------------------------------------------
    // Sure (Rental Cover) plans (stubbed)
    // Live API: https://api.sureapp.com — replace stub when API key available
    // -----------------------------------------------------------------------
    private List<InsurancePlan> getSurePlans(int days) {
        double essentialRate = 11.99;
        double plusRate      = 17.99;
        double eliteRate     = 24.99;

        return List.of(
            new InsurancePlan(
                "sure_essential",
                "SURE",
                "Essential Coverage",
                "Basic collision and theft protection up to $30,000.",
                essentialRate,
                Math.round(essentialRate * days * 100.0) / 100.0,
                "$30,000",
                "$500",
                false
            ),
            new InsurancePlan(
                "sure_plus",
                "SURE",
                "Plus Coverage",
                "Collision, theft, and personal accident coverage up to $40,000.",
                plusRate,
                Math.round(plusRate * days * 100.0) / 100.0,
                "$40,000",
                "$250",
                true
            ),
            new InsurancePlan(
                "sure_elite",
                "SURE",
                "Elite Coverage",
                "Comprehensive coverage with zero deductible and personal effects protection.",
                eliteRate,
                Math.round(eliteRate * days * 100.0) / 100.0,
                "$60,000",
                "None",
                false
            )
        );
    }
}
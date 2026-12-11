package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;

import java.time.LocalDateTime;

public final class ChennaiWorld {

    private final CustomerService customerService;
    private final CaptainService captainService;

    public Customer arun;
    public Customer divya;
    public Customer karthik;
    public Customer sneha;

    public Captain bikeKycPending;
    public Captain bikeSurya;
    public Captain autoMuruganShort;
    public Captain autoRameshDues;
    public Captain autoKumar;
    public Captain cabEcoAravindShort;
    public Captain cabEcoBalaHighDues;
    public Captain cabEcoVikram;
    public Captain cabPremPrakash;
    public Captain cabPremDeepakFlagged;

    public ChennaiWorld(CustomerService customerService, CaptainService captainService, LocalDateTime startTime) {
        this.customerService = customerService;
        this.captainService = captainService;
        seed(startTime);
    }

    private void seed(LocalDateTime startTime) {
        // 4 Customers
        arun = new Customer("Arun Kumar", "+91 98401 11111", ChennaiPlaces.EGMORE, "arun@okhdfcbank", Money.of(2000));
        divya = new Customer("Divya Menon", "+91 98401 22222", ChennaiPlaces.CHENNAI_CENTRAL, "divya@okicici", Money.of(1500));
        karthik = new Customer("Karthik Raj", "+91 98401 33333", ChennaiPlaces.T_NAGAR, "karthik@oksbi", Money.of(1000));
        sneha = new Customer("Sneha Nair", "+91 98401 44444", ChennaiPlaces.GUINDY, "sneha@okaxis", Money.of(500));

        customerService.register(arun);
        customerService.register(divya);
        customerService.register(karthik);
        customerService.register(sneha);

        // 10 Captains (>= 2 per vehicle type, spread across Chennai)
        // 1. Bike captain with KYC pending (never verified)
        bikeKycPending = new Captain("Mani K", "+91 98402 10001", ChennaiPlaces.EGMORE,
                new Bike("TN-01-AA-1001", "Honda Shine"));

        // 2. Active Bike captain
        bikeSurya = new Captain("Surya V", "+91 98402 10002", ChennaiPlaces.T_NAGAR,
                new Bike("TN-09-BB-1002", "TVS Apache", "Black"));

        // 3. Auto captain taking short trips only (max 10 km)
        autoMuruganShort = new Captain("Murugan S", "+91 98402 20001", ChennaiPlaces.CHENNAI_CENTRAL,
                new Auto("TN-01-CC-2001", "Bajaj RE"), 10.0);

        // 4. Auto captain already over ₹500 cash dues (₹540)
        autoRameshDues = new Captain("Ramesh T", "+91 98402 20002", ChennaiPlaces.GUINDY,
                new Auto("TN-07-DD-2002", "Piaggio Ape"), 50.0, 6, 4, Money.of(540));

        // 5. Healthy Auto captain
        autoKumar = new Captain("Kumar M", "+91 98402 20003", ChennaiPlaces.T_NAGAR,
                new Auto("TN-10-EE-2003", "Bajaj Compact"));

        // 6. Cab Economy captain near Central/Egmore who only takes short trips (max 10 km)
        cabEcoAravindShort = new Captain("Aravind P", "+91 98402 30001", ChennaiPlaces.CHENNAI_CENTRAL,
                new CabEconomy("TN-01-FG-3001", "Maruti Dzire"), 10.0);

        // 7. Cab Economy near T. Nagar / Guindy with ₹465 opening dues (crosses ₹500 after a cash ride)
        cabEcoBalaHighDues = new Captain("Bala G", "+91 98402 30002", ChennaiPlaces.T_NAGAR,
                new CabEconomy("TN-09-GH-3002", "Hyundai Aura", "Silver"), 60.0, 5, 5, Money.of(465));

        // 8. Healthy Cab Economy captain near Egmore
        cabEcoVikram = new Captain("Vikram S", "+91 98402 30003", ChennaiPlaces.EGMORE,
                new CabEconomy("TN-02-HJ-3003", "Tata Tigor"));

        // 9. Cab Premium captain
        cabPremPrakash = new Captain("Prakash R", "+91 98402 40001", ChennaiPlaces.ADYAR,
                new CabPremium("TN-07-JK-4001", "Toyota Innova Crysta", "Grey"));

        // 10. Cab Premium captain with low past ratings (5 ratings @ 3 stars -> avg 3.00 -> flagged!)
        cabPremDeepakFlagged = new Captain("Deepak N", "+91 98402 40002", ChennaiPlaces.CHENNAI_AIRPORT,
                new CabPremium("TN-11-KL-4002", "Kia Carens"), 60.0, 5, 3, Money.ZERO);

        Captain[] all = {
                bikeKycPending, bikeSurya,
                autoMuruganShort, autoRameshDues, autoKumar,
                cabEcoAravindShort, cabEcoBalaHighDues, cabEcoVikram,
                cabPremPrakash, cabPremDeepakFlagged
        };
        for (Captain c : all) {
            captainService.register(c);
        }

        try {
            bikeSurya.verifyKyc();
            bikeSurya.goOnline(ChennaiPlaces.T_NAGAR, startTime);

            autoMuruganShort.verifyKyc();
            autoMuruganShort.goOnline(ChennaiPlaces.CHENNAI_CENTRAL, startTime);

            autoRameshDues.verifyKyc();
            autoRameshDues.goOnline(ChennaiPlaces.GUINDY, startTime);

            autoKumar.verifyKyc();
            autoKumar.goOnline(ChennaiPlaces.T_NAGAR, startTime);

            cabEcoAravindShort.verifyKyc();
            cabEcoAravindShort.goOnline(ChennaiPlaces.CHENNAI_CENTRAL, startTime);

            cabEcoBalaHighDues.verifyKyc();
            cabEcoBalaHighDues.goOnline(ChennaiPlaces.T_NAGAR, startTime);

            cabEcoVikram.verifyKyc();
            cabEcoVikram.goOnline(ChennaiPlaces.EGMORE, startTime);

            cabPremPrakash.verifyKyc();
            cabPremPrakash.goOnline(ChennaiPlaces.ADYAR, startTime);

            cabPremDeepakFlagged.verifyKyc();
            cabPremDeepakFlagged.goOnline(ChennaiPlaces.CHENNAI_AIRPORT, startTime);
        } catch (CaptainNotEligibleException ex) {
            throw new IllegalStateException("Failed to bring seeded captains online", ex);
        }
    }
}

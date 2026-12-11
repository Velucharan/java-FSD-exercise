package com.ridehailing.check;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * Automated verification suite covering all 25 required checks + Worked Examples 1, 2, 3.
 */
public class SelfCheck {

    private int passed = 0;
    private int failed = 0;

    public static void main(String[] args) {
        SelfCheck sc = new SelfCheck();
        sc.runAll();
    }

    private void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS | " + name);
        } else {
            failed++;
            System.out.println("FAIL | " + name);
        }
    }

    private void runAll() {
        FareService fareService = new FareService();
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 4, 10, 14, 0));
        Random rng = new Random(100L);

        // 1. Money rounding HALF_UP
        check("01. Money.of(\"10.005\") == ₹10.01",
                Money.of("10.005").equals(Money.of("10.01")));

        // 2. Negative money throws IllegalArgumentException
        boolean negThrew = false;
        try {
            Money.of(10).minus(Money.of(20));
        } catch (IllegalArgumentException ex) {
            negThrew = true;
        }
        check("02. Money.of(10).minus(Money.of(20)) throws IllegalArgumentException", negThrew);

        // 3. Invalid number plate throws IllegalArgumentException
        boolean badPlateThrew = false;
        try {
            new Bike("KA-01-AB-1234", "Splendor");
        } catch (IllegalArgumentException ex) {
            badPlateThrew = true;
        }
        check("03. Non-TN plate rejected with IllegalArgumentException", badPlateThrew);

        // 4. Bike minimum fare
        Bike bike = new Bike("TN-01-AB-1234", "Splendor");
        check("04. Bike 1 km 3 min equals minimum fare ₹25.00",
                bike.calculateBaseFare(1.0, 3).equals(Money.of("25.00")));

        // 5. Worked Example 1: Cab Economy, 10km, 25min, no surge -> ₹238.88
        CabEconomy cabEco = new CabEconomy("TN-09-CD-5678", "Dzire");
        FareReceipt ex1 = fareService.buildFinalReceipt(
                cabEco, 10.0, 25L, BigDecimal.ONE,
                LocalDateTime.of(2026, 4, 10, 14, 0), 0L, null, List.of());
        check("05. Worked Example 1 total equals ₹238.88",
                ex1.getTotal().equals(Money.of("238.88")) && ex1.getGst().equals(Money.of("11.38")));

        // 6. Worked Example 2: Night Auto, 8km, 20min, surge 1.2, waited 6min, FIRSTRIDE, ₹25 old fee -> ₹178.00
        Auto auto = new Auto("TN-01-EF-9012", "Bajaj RE");
        Captain prevCapt = new Captain("Old Capt", "+91 98000 00001", ChennaiPlaces.EGMORE, auto);
        FareReceipt ex2 = fareService.buildFinalReceipt(
                auto, 8.0, 20L, new BigDecimal("1.2"),
                LocalDateTime.of(2026, 4, 10, 23, 30), 6L, "FIRSTRIDE",
                List.of(new OutstandingFee("No show", Money.of(25), prevCapt, clock.now())));
        check("06. Worked Example 2 total equals ₹178.00",
                ex2.getTotal().equals(Money.of("178.00"))
                        && ex2.getSubtotal().equals(Money.of("169.52"))
                        && ex2.getGst().equals(Money.of("8.48")));

        // 7. Surge: peak, hotspot, 4 open requests, 2 free captains -> 1.8
        BigDecimal surge7 = fareService.calculateSurge(
                ChennaiPlaces.CHENNAI_CENTRAL,
                LocalDateTime.of(2026, 4, 10, 9, 0),
                4, 2);
        check("07. Surge peak + hotspot + 4 open + 2 captains == 1.8",
                surge7.compareTo(new BigDecimal("1.8")) == 0);

        // 8. Surge with 0 free captains at 3 PM -> 1.5
        BigDecimal surge8 = fareService.calculateSurge(
                ChennaiPlaces.EGMORE,
                LocalDateTime.of(2026, 4, 10, 15, 0),
                0, 0);
        check("08. Surge 0 free captains at 3 PM == 1.5",
                surge8.compareTo(new BigDecimal("1.5")) == 0);

        // Setup shared services for checks 9-25
        CaptainService cs = new CaptainService();
        MatchingService ms = new MatchingService();
        PaymentService ps = new PaymentService();
        EarningsService es = new EarningsService();
        NotificationLog nLog = new NotificationLog();
        SmsNotifier sms = new SmsNotifier(nLog);
        RideService rs = new RideService(cs, fareService, ms, ps, es,
                List.of(new PushNotifier(nLog), sms), clock, rng);

        Customer c1 = new Customer("Test User", "+91 98400 11111", ChennaiPlaces.EGMORE, "test@okaxis", Money.of(50));
        Captain capCab = new Captain("Capt Cab", "+91 98400 22222", ChennaiPlaces.EGMORE,
                new CabEconomy("TN-01-XY-1111", "Aura"));
        capCab.verifyKyc();
        try {
            capCab.goOnline(ChennaiPlaces.EGMORE, clock.now());
        } catch (Exception ignored) {
        }
        cs.register(capCab);

        // 9. Booking with an active ride throws ActiveRideExistsException
        boolean activeThrew = false;
        Ride activeRide = null;
        try {
            activeRide = rs.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM, VehicleType.CAB_ECONOMY, 1);
            rs.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM, VehicleType.CAB_ECONOMY, 1);
        } catch (ActiveRideExistsException ex) {
            activeThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("09. Booking with an active ride throws ActiveRideExistsException", activeThrew);

        // 10. 4 passengers on an Auto throws InvalidBookingException
        Customer c2 = new Customer("User Two", "+91 98400 33333", ChennaiPlaces.T_NAGAR, "u2@okaxis");
        boolean tooManyPaxThrew = false;
        try {
            rs.bookRide(c2, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY, VehicleType.AUTO, 4);
        } catch (InvalidBookingException ex) {
            tooManyPaxThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("10. 4 passengers on Auto throws InvalidBookingException", tooManyPaxThrew);

        // 11. Calling start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException
        boolean startWhileAssignedThrew = false;
        try {
            capCab.acceptRide(activeRide.getId(), clock.now());
            activeRide.assignCaptain(capCab, clock.now(), clock.now().plusMinutes(2));
            activeRide.start(activeRide.revealOtpTo(c1), clock.now(), 20);
        } catch (InvalidRideStatusException ex) {
            startWhileAssignedThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("11. start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException", startWhileAssignedThrew);

        // 12. Cancelling IN_PROGRESS ride throws InvalidRideStatusException
        boolean cancelInProgressThrew = false;
        try {
            clock.advanceMinutes(3);
            capCab.reachPickup(ChennaiPlaces.EGMORE);
            activeRide.markArrived(clock.now());
            activeRide.start(activeRide.revealOtpTo(c1), clock.now(), 20);
            activeRide.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS,
                    CancellationReason.Party.CUSTOMER, Money.ZERO, clock.now());
        } catch (InvalidRideStatusException ex) {
            cancelInProgressThrew = true;
        } catch (RideHailingException ignored) {
        }
        check("12. Cancelling IN_PROGRESS ride throws InvalidRideStatusException", cancelInProgressThrew);

        // 14. Changing destination twice throws on 2nd call
        boolean secondChangeThrew = false;
        try {
            activeRide.changeDestination(ChennaiPlaces.PERUNGUDI, clock.now(), 15);
            activeRide.changeDestination(ChennaiPlaces.ADYAR, clock.now(), 10);
        } catch (InvalidRideStatusException ex) {
            secondChangeThrew = true;
        }
        check("14. Changing destination twice throws InvalidRideStatusException", secondChangeThrew);

        // 19. Captain on a ride calls goOffline() throws CaptainBusyException
        boolean offlineWhileOnRideThrew = false;
        try {
            capCab.goOffline();
        } catch (CaptainBusyException ex) {
            offlineWhileOnRideThrew = true;
        }
        check("19. Captain on a ride calling goOffline() throws CaptainBusyException", offlineWhileOnRideThrew);

        // 16 & 17: Complete trip with receipt ₹238.88, try Wallet with ₹50, then pay Cash & try paying again
        boolean walletFailedCorrectly = false;
        boolean payCompletedTwiceThrew = false;
        try {
            clock.advanceMinutes(25);
            activeRide.reachDestination(clock.now());
            FareReceipt r238 = new FareReceipt(10.0, 25L, BigDecimal.ONE,
                    Money.of("227.50"), Money.ZERO, Money.ZERO, Money.ZERO, null, Money.ZERO, List.of());
            activeRide.attachReceipt(r238);
            try {
                rs.collectPayment(activeRide, PaymentMethod.WALLET);
            } catch (InsufficientWalletBalanceException ex) {
                walletFailedCorrectly = c1.getWalletBalance().equals(Money.of(50));
            }
            rs.collectPayment(activeRide, PaymentMethod.CASH);
            try {
                rs.collectPayment(activeRide, PaymentMethod.CASH);
            } catch (InvalidRideStatusException ex) {
                payCompletedTwiceThrew = true;
            }
        } catch (RideHailingException ignored) {
        }
        check("16. Wallet ₹50 for ₹238.88 throws InsufficientWalletBalanceException & keeps ₹50", walletFailedCorrectly);
        check("17. Paying COMPLETED ride again throws InvalidRideStatusException", payCompletedTwiceThrew);

        // 13. Third wrong OTP auto-cancels with OTP_FAILED and fee ₹0
        boolean thirdWrongOtpAutoCancelled = false;
        Ride otpRide = null;
        try {
            otpRide = rs.bookRide(c2, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
            capCab.goOffline();
            capCab.goOnline(ChennaiPlaces.T_NAGAR, clock.now());
            capCab.acceptRide(otpRide.getId(), clock.now());
            otpRide.assignCaptain(capCab, clock.now(), clock.now().plusMinutes(1));
            clock.advanceMinutes(2);
            capCab.reachPickup(ChennaiPlaces.T_NAGAR);
            otpRide.markArrived(clock.now());
            for (int i = 0; i < 3; i++) {
                try {
                    otpRide.start("0000", clock.now(), 10);
                } catch (InvalidOtpException ignored) {
                }
            }
            thirdWrongOtpAutoCancelled = otpRide.getStatus() == RideStatus.CANCELLED
                    && otpRide.getCancellationReason() == CancellationReason.OTP_FAILED
                    && otpRide.getCancellationFee().isZero();
        } catch (RideHailingException ignored) {
        }
        check("13. Third wrong OTP auto-cancels with OTP_FAILED and ₹0 fee", thirdWrongOtpAutoCancelled);

        // 15. Customer cancels within 2 min -> ₹0 fee
        boolean cancelWithin2MinFree = false;
        try {
            Customer c3 = new Customer("User Three", "+91 98400 44444", ChennaiPlaces.T_NAGAR, "u3@okaxis");
            Ride rCancel2 = rs.bookRide(c3, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
            rs.assignCaptain(rCancel2, new java.util.ArrayList<>());
            clock.advanceMinutes(1);
            rs.cancelByCustomer(rCancel2);
            cancelWithin2MinFree = rCancel2.getStatus() == RideStatus.CANCELLED
                    && rCancel2.getCancellationFee().isZero();
        } catch (RideHailingException ignored) {
        }
        check("15. Customer cancels within 2 min has ₹0 fee", cancelWithin2MinFree);

        // 18. Captain with ₹540 dues on cash ride -> Not eligible
        Captain highDuesCapt = new Captain("Dues Capt", "+91 98400 55555", ChennaiPlaces.EGMORE,
                new CabEconomy("TN-09-ZZ-9999", "Dzire"), 60.0, 5, 5, Money.of(540));
        highDuesCapt.verifyKyc();
        try {
            highDuesCapt.goOnline(ChennaiPlaces.EGMORE, clock.now());
        } catch (Exception ignored) {
        }
        Ride cashProbeRide = new Ride(new RideRequest(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY,
                VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH, null, clock.now()),
                BigDecimal.ONE,
                fareService.estimateForVehicle(VehicleType.CAB_ECONOMY, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, clock.now(), 0, 1),
                rng);
        String duesReason = ms.ineligibilityReason(highDuesCapt, cashProbeRide, clock.now());
        check("18. Captain with ₹540 dues is ineligible for cash ride", duesReason != null && duesReason.contains("blocked"));

        // 20. Rating a cancelled ride throws InvalidRideStatusException
        RatingService ratingService = new RatingService();
        boolean ratingCancelledThrew = false;
        try {
            ratingService.rateCaptain(otpRide, 5);
        } catch (InvalidRideStatusException ex) {
            ratingCancelledThrew = true;
        }
        check("20. Rating a cancelled ride throws InvalidRideStatusException", ratingCancelledThrew);

        // 21. SmsNotifier.handles(RIDE_STARTED) == false
        check("21. SmsNotifier.handles(RIDE_STARTED) is false", !sms.handles(RideEvent.RIDE_STARTED));

        // 22. Another customer asks for OTP throws IllegalArgumentException
        boolean otherOtpThrew = false;
        try {
            activeRide.revealOtpTo(c2);
        } catch (IllegalArgumentException ex) {
            otherOtpThrew = true;
        }
        check("22. Another customer requesting OTP throws IllegalArgumentException", otherOtpThrew);

        // 23. getRideHistory().add(...) throws UnsupportedOperationException
        boolean historyUnmodifiable = false;
        try {
            c1.getRideHistory().add(activeRide);
        } catch (UnsupportedOperationException ex) {
            historyUnmodifiable = true;
        }
        check("23. getRideHistory() is unmodifiable", historyUnmodifiable);

        // 24. Two Money.of(20) objects equal
        check("24. Money.of(20).equals(Money.of(\"20.00\")) is true",
                Money.of(20).equals(Money.of("20.00")));

        // 25. EarningsService.isBalanced() is true
        check("25. EarningsService.isBalanced() is true", es.isBalanced());

        // Bonus Check 26: Worked Example 3 cash split matches paisa for paisa
        EarningsService ex3Es = new EarningsService();
        Customer nightCust = new Customer("Night User", "+91 98400 77777", ChennaiPlaces.T_NAGAR, "night@ok");
        Captain rideAutoCapt = new Captain("Night Auto Capt", "+91 98400 88888", ChennaiPlaces.T_NAGAR, auto);
        rideAutoCapt.verifyKyc();
        try {
            rideAutoCapt.goOnline(ChennaiPlaces.T_NAGAR, clock.now());
            Ride nightCashRide = new Ride(
                    new RideRequest(nightCust, ChennaiPlaces.T_NAGAR, ChennaiPlaces.ADYAR,
                            VehicleType.AUTO, 1, PaymentMethod.CASH, "FIRSTRIDE", clock.now()),
                    new BigDecimal("1.2"),
                    fareService.estimateForVehicle(VehicleType.AUTO, ChennaiPlaces.T_NAGAR, ChennaiPlaces.ADYAR, clock.now(), 0, 1),
                    rng);
            rideAutoCapt.acceptRide(nightCashRide.getId(), clock.now());
            nightCashRide.assignCaptain(rideAutoCapt, clock.now(), clock.now());
            nightCashRide.markArrived(clock.now());
            nightCashRide.start(nightCashRide.revealOtpTo(nightCust), clock.now(), 20);
            clock.advanceMinutes(20);
            nightCashRide.reachDestination(clock.now());
            nightCashRide.attachReceipt(ex2);
            ex3Es.recordPayment(nightCashRide, PaymentMethod.CASH, clock.now());
            EarningsService.DayEarnings rideCaptDay = ex3Es.getDayEarnings(rideAutoCapt.getId(), clock.today());
            EarningsService.DayEarnings prevCaptDay = ex3Es.getDayEarnings(prevCapt.getId(), clock.today());
            boolean ex3Ok = rideCaptDay.getRideEarnings().equals(Money.of("115.62"))
                    && prevCaptDay.getFeeEarnings().equals(Money.of("20.00"))
                    && ex3Es.getTotalCommission().equals(Money.of("33.90"))
                    && ex3Es.getTotalGst().equals(Money.of("8.48"))
                    && rideAutoCapt.getDuesOwed().equals(Money.of("62.38"))
                    && ex3Es.isBalanced();
            check("26. Worked Example 3 cash split & dues (₹62.38) exact to paisa", ex3Ok);
        } catch (Exception ex) {
            check("26. Worked Example 3 cash split & dues (₹62.38) exact to paisa", false);
        }

        // Bonus Check 27: Location equality ignores name, compares coordinates only
        Location locA = new Location("Spot A", 13.0732, 80.2609);
        Location locB = new Location("Egmore Alias", 13.0732, 80.2609);
        check("27. Location equals() compares coordinates regardless of name", locA.equals(locB));

        System.out.println("\nSummary: " + passed + " PASSED, " + failed + " FAILED (Total: " + (passed + failed) + ")");
        if (failed > 0) {
            System.exit(1);
        }
    }
}

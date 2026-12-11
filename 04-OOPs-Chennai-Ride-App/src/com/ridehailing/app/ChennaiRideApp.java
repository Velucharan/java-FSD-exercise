package com.ridehailing.app;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Simulates one full deterministic day in Chennai across all 12 assignment scenarios.
 */
public class ChennaiRideApp {

    public static void main(String[] args) {
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 4, 10, 8, 30));
        Random seededRandom = new Random(42L);

        CustomerService customerService = new CustomerService();
        CaptainService captainService = new CaptainService();
        FareService fareService = new FareService();
        MatchingService matchingService = new MatchingService();
        PaymentService paymentService = new PaymentService();
        EarningsService earningsService = new EarningsService();
        RatingService ratingService = new RatingService();

        NotificationLog notificationLog = new NotificationLog();
        List<Notifier> notifiers = List.of(
                new PushNotifier(notificationLog),
                new SmsNotifier(notificationLog),
                new WhatsAppNotifier(notificationLog)
        );

        RideService rideService = new RideService(
                captainService, fareService, matchingService, paymentService,
                earningsService, notifiers, clock, seededRandom
        );

        ChennaiWorld world = new ChennaiWorld(customerService, captainService, clock.now());
        List<Ride> completedRides = new ArrayList<>();

        printHeader("CHENNAI RIDE APP — SIMULATED DAY (Start: " + clock.formattedTime() + ")");
        System.out.println("Seeded " + customerService.getAllCustomers().size() + " customers and "
                + captainService.getAllCaptains().size() + " captains.\n");

        // 1. Fare estimates at 9:10 AM (Peak Hour)
        clock.advanceMinutes(40); // 09:10 AM
        printHeader("1. FARE ESTIMATES: Egmore -> Tambaram at " + clock.formattedTime() + " (Peak Hour)");
        List<FareEstimate> estimates = rideService.showEstimates(ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM);
        for (FareEstimate est : estimates) {
            System.out.println("  " + est);
        }

        // 2. Happy Path: Cab Economy Egmore -> Tambaram paid by Wallet
        printHeader("2. HAPPY PATH: Cab Economy Egmore -> Tambaram (Wallet)");
        try {
            Ride r2 = rideService.bookRide(world.arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            List<String> offerLog = new ArrayList<>();
            Captain assigned = rideService.assignCaptain(r2, offerLog);
            System.out.println("Offer Log:");
            offerLog.forEach(System.out::println);

            long eta = assigned.getVehicle().travelMinutes(
                    assigned.getLocation().distanceTo(ChennaiPlaces.EGMORE), true, false);
            clock.advanceMinutes(eta + 1);
            rideService.captainArrives(r2);

            clock.advanceMinutes(2);
            rideService.startRide(r2, r2.revealOtpTo(world.arun));

            long tripMins = assigned.getVehicle().travelMinutes(
                    ChennaiPlaces.EGMORE.distanceTo(ChennaiPlaces.TAMBARAM), true, false);
            clock.advanceMinutes(tripMins);
            FareReceipt receipt = rideService.completeTripAndGenerateReceipt(r2);
            rideService.collectPayment(r2, PaymentMethod.WALLET);
            completedRides.add(r2);

            System.out.println(r2.timelineAsText());
            System.out.println("Receipt:\n" + receipt.formatText());
        } catch (RideHailingException ex) {
            System.out.println("Business failure in Scenario 2: " + ex.getMessage());
        }

        // 3. Rejections: Long trip rejected by short-trip captain, accepted by next
        clock.setTime(LocalDateTime.of(2026, 4, 10, 10, 15));
        printHeader("3. CAPTAIN REJECTIONS: Long trip rejected by short-trip captain at " + clock.formattedTime());
        try {
            world.divya.moveCustomerTo(ChennaiPlaces.CHENNAI_CENTRAL);
            world.cabEcoVikram.goOffline();
            world.cabEcoVikram.goOnline(ChennaiPlaces.EGMORE, clock.now()); // Free at Egmore (~1.5 km from Central)

            Ride r3 = rideService.bookRide(world.divya, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.SHOLINGANALLUR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI);
            List<String> offerLog3 = new ArrayList<>();
            Captain c3 = rideService.assignCaptain(r3, offerLog3);
            System.out.println("Offer Log (Chennai Central is a hotspot during peak):");
            offerLog3.forEach(System.out::println);

            clock.advanceMinutes(10);
            rideService.captainArrives(r3);
            clock.advanceMinutes(1);
            rideService.startRide(r3, r3.revealOtpTo(world.divya));
            long tripMins = c3.getVehicle().travelMinutes(
                    ChennaiPlaces.CHENNAI_CENTRAL.distanceTo(ChennaiPlaces.SHOLINGANALLUR), true, true);
            clock.advanceMinutes(tripMins);
            rideService.completeTripAndGenerateReceipt(r3);
            rideService.collectPayment(r3, PaymentMethod.UPI);
            completedRides.add(r3);
            System.out.println("Completed by " + c3.getName() + ". Paid: " + r3.getReceipt().getTotal());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 3: " + ex.getMessage());
        }

        // 4. Late Cancellation: Customer cancels 4 min after assignment -> fee added to next ride
        clock.setTime(LocalDateTime.of(2026, 4, 10, 12, 0));
        printHeader("4. LATE CANCELLATION: Customer cancels 4 min after assignment at " + clock.formattedTime());
        try {
            world.karthik.moveCustomerTo(ChennaiPlaces.T_NAGAR);
            Ride r4Cancel = rideService.bookRide(world.karthik, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.assignCaptain(r4Cancel, new ArrayList<>());
            clock.advanceMinutes(4); // > 2 min free window
            rideService.cancelByCustomer(r4Cancel);
            System.out.println("Cancelled " + r4Cancel.getId() + " with late-cancel fee " + r4Cancel.getCancellationFee());
            System.out.println("Karthik outstanding fees: " + world.karthik.getOutstandingFees());

            // Next ride carries forward the fee
            Ride r4Next = rideService.bookRide(world.karthik, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.AUTO, 2, PaymentMethod.WALLET);
            Captain c4 = rideService.assignCaptain(r4Next, new ArrayList<>());
            clock.advanceMinutes(5);
            rideService.captainArrives(r4Next);
            clock.advanceMinutes(1);
            rideService.startRide(r4Next, r4Next.revealOtpTo(world.karthik));
            clock.advanceMinutes(15);
            FareReceipt r4Receipt = rideService.completeTripAndGenerateReceipt(r4Next);
            rideService.collectPayment(r4Next, PaymentMethod.WALLET);
            completedRides.add(r4Next);
            System.out.println("Next ride receipt includes carried-forward fee:\n" + r4Receipt.formatText());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 4: " + ex.getMessage());
        }

        // 5. No-Show: Captain waits 5 minutes at pickup and cancels
        clock.setTime(LocalDateTime.of(2026, 4, 10, 13, 30));
        printHeader("5. CUSTOMER NO-SHOW: Captain waits 5 min and cancels at " + clock.formattedTime());
        try {
            world.sneha.moveCustomerTo(ChennaiPlaces.T_NAGAR);
            world.bikeSurya.goOffline();
            world.bikeSurya.goOnline(ChennaiPlaces.T_NAGAR, clock.now());

            Ride r5 = rideService.bookRide(world.sneha, ChennaiPlaces.T_NAGAR, ChennaiPlaces.ADYAR,
                    VehicleType.BIKE, 1, PaymentMethod.WALLET);
            rideService.assignCaptain(r5, new ArrayList<>());
            clock.advanceMinutes(2);
            rideService.captainArrives(r5);
            clock.advanceMinutes(5); // Captain waits 5 min
            rideService.cancelNoShowByCaptain(r5);
            System.out.println("Cancelled " + r5.getId() + " as NO_SHOW. Outstanding fees on Sneha: "
                    + world.sneha.getOutstandingFees());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 5: " + ex.getMessage());
        }

        // 6. Wrong OTP twice then right; separate ride with 3 wrong OTPs (auto-cancelled)
        clock.setTime(LocalDateTime.of(2026, 4, 10, 14, 30));
        printHeader("6. OTP VERIFICATION & AUTO-CANCEL AT " + clock.formattedTime());
        try {
            world.sneha.moveCustomerTo(ChennaiPlaces.T_NAGAR);
            Ride r6Ok = rideService.bookRide(world.sneha, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.BIKE, 1, PaymentMethod.CASH);
            rideService.assignCaptain(r6Ok, new ArrayList<>());
            clock.advanceMinutes(2);
            rideService.captainArrives(r6Ok);
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    rideService.startRide(r6Ok, "0000");
                } catch (RideHailingException ex) {
                    System.out.println("  Attempt " + attempt + " blocked: " + ex.getMessage());
                }
            }
            rideService.startRide(r6Ok, r6Ok.revealOtpTo(world.sneha));
            clock.advanceMinutes(12);
            rideService.completeTripAndGenerateReceipt(r6Ok);
            rideService.collectPayment(r6Ok, PaymentMethod.CASH);
            completedRides.add(r6Ok);
            System.out.println("  3rd attempt succeeded! Ride completed with previous no-show fee paid: "
                    + r6Ok.getReceipt().getTotal());

            // Separate ride: 3 wrong OTPs -> auto-cancel
            world.arun.moveCustomerTo(ChennaiPlaces.TAMBARAM);
            world.autoKumar.goOffline();
            world.autoKumar.goOnline(ChennaiPlaces.CHROMEPET, clock.now()); // ~4.5 km from Tambaram
            Ride r6Fail = rideService.bookRide(world.arun, ChennaiPlaces.TAMBARAM, ChennaiPlaces.CHROMEPET,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.assignCaptain(r6Fail, new ArrayList<>());
            clock.advanceMinutes(15);
            rideService.captainArrives(r6Fail);
            for (int i = 1; i <= 3; i++) {
                try {
                    rideService.startRide(r6Fail, "9999");
                } catch (RideHailingException ex) {
                    System.out.println("  Auto-cancel test attempt " + i + ": " + ex.getMessage());
                }
            }
            System.out.println("  Final status of " + r6Fail.getId() + ": " + r6Fail.getStatus()
                    + " (" + r6Fail.getCancellationReason() + "), fee: " + r6Fail.getCancellationFee());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 6: " + ex.getMessage());
        }

        // 7. Change destination mid-trip AND End Early on another ride
        clock.setTime(LocalDateTime.of(2026, 4, 10, 15, 30));
        printHeader("7. CHANGE DESTINATION & END EARLY AT " + clock.formattedTime());
        try {
            // Change destination ride
            world.arun.moveCustomerTo(ChennaiPlaces.ADYAR);
            Ride r7Change = rideService.bookRide(world.arun, ChennaiPlaces.ADYAR, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_PREMIUM, 3, PaymentMethod.WALLET);
            rideService.assignCaptain(r7Change, new ArrayList<>());
            clock.advanceMinutes(3);
            rideService.captainArrives(r7Change);
            rideService.startRide(r7Change, r7Change.revealOtpTo(world.arun));
            clock.advanceMinutes(5);
            Location midway = ChennaiPlaces.ADYAR.pointTowards(ChennaiPlaces.T_NAGAR, 0.5, "Kotturpuram");
            r7Change.moveVehicleTo(midway, clock.now());
            rideService.changeDestination(r7Change, ChennaiPlaces.PERUNGUDI);
            clock.advanceMinutes(12);
            rideService.completeTripAndGenerateReceipt(r7Change);
            rideService.collectPayment(r7Change, PaymentMethod.WALLET);
            completedRides.add(r7Change);
            System.out.println("  Change-dest ride actual distance: "
                    + String.format("%.2f km", r7Change.actualDistanceKm())
                    + ", Total: " + r7Change.getReceipt().getTotal());

            // End early ride
            world.divya.moveCustomerTo(ChennaiPlaces.PERUNGUDI);
            Ride r7Early = rideService.bookRide(world.divya, ChennaiPlaces.PERUNGUDI, ChennaiPlaces.CHENNAI_CENTRAL,
                    VehicleType.CAB_PREMIUM, 2, PaymentMethod.UPI);
            rideService.assignCaptain(r7Early, new ArrayList<>());
            clock.advanceMinutes(10);
            rideService.captainArrives(r7Early);
            rideService.startRide(r7Early, r7Early.revealOtpTo(world.divya));
            clock.advanceMinutes(6);
            Location earlyStop = ChennaiPlaces.PERUNGUDI.pointTowards(ChennaiPlaces.CHENNAI_CENTRAL, 0.4, "Adyar Signal");
            r7Early.moveVehicleTo(earlyStop, clock.now());
            rideService.endEarly(r7Early);
            rideService.completeTripAndGenerateReceipt(r7Early);
            rideService.collectPayment(r7Early, PaymentMethod.UPI);
            completedRides.add(r7Early);
            System.out.println("  End-early ride stopped at " + r7Early.getCurrentDrop().getName()
                    + String.format(" (%.2f km)", r7Early.actualDistanceKm())
                    + ", Total: " + r7Early.getReceipt().getTotal());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 7: " + ex.getMessage());
        }

        // 8. UPI failure during bank outage -> PAYMENT_PENDING -> booking refused -> retry Cash succeeds
        clock.setTime(LocalDateTime.of(2026, 4, 10, 17, 15));
        printHeader("8. UPI BANK OUTAGE & RETRY AT " + clock.formattedTime());
        try {
            world.karthik.moveCustomerTo(ChennaiPlaces.PERUNGUDI);
            world.cabEcoVikram.goOffline();
            world.cabEcoVikram.goOnline(ChennaiPlaces.PERUNGUDI, clock.now());

            Ride r8 = rideService.bookRide(world.karthik, ChennaiPlaces.PERUNGUDI, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI);
            Captain c8 = rideService.assignCaptain(r8, new ArrayList<>());
            clock.advanceMinutes(2);
            rideService.captainArrives(r8);
            rideService.startRide(r8, r8.revealOtpTo(world.karthik));
            long tripMins8 = c8.getVehicle().travelMinutes(
                    ChennaiPlaces.PERUNGUDI.distanceTo(ChennaiPlaces.T_NAGAR), true, true);
            clock.advanceMinutes(tripMins8);
            rideService.completeTripAndGenerateReceipt(r8);

            rideService.setBankUpiOutage(true);
            PaymentStatus attempt1 = rideService.collectPayment(r8, PaymentMethod.UPI);
            System.out.println("  First payment attempt status: " + attempt1 + ", Ride status: " + r8.getStatus());

            try {
                rideService.bookRide(world.karthik, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                        VehicleType.BIKE, 1);
            } catch (RideHailingException blocked) {
                System.out.println("  Blocked new booking as expected: " + blocked.getMessage());
            }

            rideService.setBankUpiOutage(false);
            PaymentStatus retryStatus = rideService.collectPayment(r8, PaymentMethod.CASH);
            completedRides.add(r8);
            System.out.println("  Retry with Cash status: " + retryStatus + ", Ride status: " + r8.getStatus());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 8: " + ex.getMessage());
        }

        // 9. Cash dues: Captain crosses ₹500 dues and is skipped for next cash ride
        clock.setTime(LocalDateTime.of(2026, 4, 10, 18, 30));
        printHeader("9. CASH DUES LIMIT (> ₹500 BLOCK) AT " + clock.formattedTime());
        try {
            world.arun.moveCustomerTo(ChennaiPlaces.GUINDY);
            // Position Bala (who started at ₹465 dues) near Guindy and Vikram farther away
            world.cabEcoVikram.goOffline();
            world.cabEcoVikram.goOnline(ChennaiPlaces.ADYAR, clock.now()); // ~4 km away
            world.cabEcoBalaHighDues.goOffline();
            world.cabEcoBalaHighDues.goOnline(ChennaiPlaces.GUINDY, clock.now()); // right at Guindy

            Ride r9Cash = rideService.bookRide(world.arun, ChennaiPlaces.GUINDY, ChennaiPlaces.CHENNAI_CENTRAL,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            List<String> log9a = new ArrayList<>();
            Captain c9a = rideService.assignCaptain(r9Cash, log9a);
            System.out.println("  Before crossing ₹500 -> assigned " + c9a.getName() + " (opening dues: " + c9a.getDuesOwed() + ")");
            clock.advanceMinutes(2);
            rideService.captainArrives(r9Cash);
            rideService.startRide(r9Cash, r9Cash.revealOtpTo(world.arun));
            long tripMins9a = c9a.getVehicle().travelMinutes(
                    ChennaiPlaces.GUINDY.distanceTo(ChennaiPlaces.CHENNAI_CENTRAL), true, false);
            clock.advanceMinutes(tripMins9a);
            rideService.completeTripAndGenerateReceipt(r9Cash);
            rideService.collectPayment(r9Cash, PaymentMethod.CASH);
            completedRides.add(r9Cash);
            System.out.println("  After cash ride, " + c9a.getName() + " dues increased to " + c9a.getDuesOwed()
                    + " (blockedForCash=" + c9a.isBlockedForCash() + ")");

            // Next cash ride near Perungudi/Central should skip Bala!
            world.arun.moveCustomerTo(ChennaiPlaces.CHENNAI_CENTRAL);
            world.cabEcoBalaHighDues.goOffline();
            world.cabEcoBalaHighDues.goOnline(ChennaiPlaces.CHENNAI_CENTRAL, clock.now());
            world.cabEcoVikram.goOffline();
            world.cabEcoVikram.goOnline(ChennaiPlaces.EGMORE, clock.now());

            Ride r9Next = rideService.bookRide(world.arun, ChennaiPlaces.CHENNAI_CENTRAL, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            List<String> log9b = new ArrayList<>();
            Captain c9b = rideService.assignCaptain(r9Next, log9b);
            System.out.println("  Next cash ride offer log:");
            log9b.forEach(System.out::println);
            clock.advanceMinutes(15);
            rideService.captainArrives(r9Next);
            rideService.startRide(r9Next, r9Next.revealOtpTo(world.arun));
            long tripMins9b = c9b.getVehicle().travelMinutes(
                    ChennaiPlaces.CHENNAI_CENTRAL.distanceTo(ChennaiPlaces.TAMBARAM), true, false);
            clock.advanceMinutes(tripMins9b);
            rideService.completeTripAndGenerateReceipt(r9Next);
            rideService.collectPayment(r9Next, PaymentMethod.CASH);
            completedRides.add(r9Next);
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 9: " + ex.getMessage());
        }

        // 10. Night ride at 11:15 PM (within night window 11 PM - 5 AM, finishes before midnight) with FIRSTRIDE coupon
        clock.setTime(LocalDateTime.of(2026, 4, 10, 23, 15));
        printHeader("10. NIGHT RIDE AT " + clock.formattedTime() + " WITH FIRSTRIDE COUPON");
        try {
            world.sneha.moveCustomerTo(ChennaiPlaces.T_NAGAR);
            world.autoKumar.goOffline();
            world.autoKumar.goOnline(ChennaiPlaces.T_NAGAR, clock.now());

            Ride r10 = rideService.bookRide(world.sneha, ChennaiPlaces.T_NAGAR, ChennaiPlaces.SHOLINGANALLUR,
                    VehicleType.AUTO, 2, PaymentMethod.UPI, "FIRSTRIDE");
            Captain c10 = rideService.assignCaptain(r10, new ArrayList<>());
            clock.advanceMinutes(2);
            rideService.captainArrives(r10);
            rideService.startRide(r10, r10.revealOtpTo(world.sneha));
            long nightMins = c10.getVehicle().travelMinutes(
                    ChennaiPlaces.T_NAGAR.distanceTo(ChennaiPlaces.SHOLINGANALLUR), false, false);
            clock.advanceMinutes(nightMins);
            FareReceipt nightReceipt = rideService.completeTripAndGenerateReceipt(r10);
            rideService.collectPayment(r10, PaymentMethod.UPI);
            completedRides.add(r10);
            System.out.println("Night Ride Receipt:\n" + nightReceipt.formatText());
        } catch (RideHailingException ex) {
            System.out.println("Handled error in Scenario 10: " + ex.getMessage());
        }

        // 11. Ratings, Leaderboard & Flagged Captains
        printHeader("11. RATINGS, LEADERBOARD & FLAGGED CAPTAINS");
        int idx = 0;
        for (Ride r : completedRides) {
            try {
                int capStars = (idx % 2 == 0) ? 5 : 4;
                ratingService.rateCaptain(r, capStars);
                ratingService.rateCustomer(r, 5);
                idx++;
            } catch (RideHailingException ex) {
                System.out.println("  Rating error: " + ex.getMessage());
            }
        }
        System.out.println("Captain Leaderboard:");
        for (Captain c : ratingService.leaderboard(captainService.getAllCaptains())) {
            System.out.printf("  %-14s | Avg %.2f (%d ratings) | Acceptance %.1f%%%n",
                    c.getName(), c.getAverageRating(), c.getRatingCount(), c.getAcceptanceRate());
        }
        System.out.println("Flagged Captains (avg < 4.0 with >= 5 ratings):");
        List<Captain> flagged = ratingService.flaggedCaptains(captainService.getAllCaptains());
        if (flagged.isEmpty()) {
            System.out.println("  None");
        } else {
            flagged.forEach(c -> System.out.printf("  [FLAGGED] %s (%s) - Avg %.2f (%d ratings)%n",
                    c.getName(), c.getId(), c.getAverageRating(), c.getRatingCount()));
        }

        // 12. End-of-day report
        printHeader("12. END-OF-DAY EARNINGS REPORT");
        LocalDate day = clock.today();
        for (Map<LocalDate, EarningsService.DayEarnings> capMap : earningsService.getAllLedger().values()) {
            EarningsService.DayEarnings de = capMap.get(day);
            if (de != null) {
                System.out.printf("  %-14s | Rides: %2d | Ride Earn: %9s | Fee Earn: %8s | Total Earn: %9s | Cash: %9s | Digital: %9s%n",
                        de.getCaptainName(), de.getRidesCompleted(), de.getRideEarnings(),
                        de.getFeeEarnings(), de.getTotalCaptainEarnings(),
                        de.getCashCollected(), de.getDigitalCollected());
            }
        }
        System.out.println("---------------------------------------------------------------------");
        System.out.println("  Paid by Customers   : " + earningsService.getTotalPaidByCustomers());
        System.out.println("  Captain Earnings    : " + earningsService.getTotalCaptainEarnings());
        System.out.println("  Platform Commission : " + earningsService.getTotalCommission());
        System.out.println("  GST (5%)            : " + earningsService.getTotalGst());
        System.out.println("  Cash Collected      : " + earningsService.getTotalCashCollected());
        System.out.println("  Digital Collected   : " + earningsService.getTotalDigitalCollected());
        System.out.println("  Books balanced      : " + (earningsService.isBalanced() ? "YES" : "NO"));
    }

    private static void printHeader(String title) {
        System.out.println("\n=====================================================================");
        System.out.println(title);
        System.out.println("=====================================================================");
    }
}

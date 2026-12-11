package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Core orchestration service. Holds Notifier list without inspecting concrete types.
 */
public class RideService {

    public static final double MIN_TRIP_KM = 0.5;
    public static final double MAX_TRIP_KM = 60.0;
    public static final double MAX_PICKUP_DISTANCE_KM = 1.0;
    public static final long FREE_CANCEL_MINUTES = 2;
    public static final long NO_SHOW_WAIT_MINUTES = 5;

    private final CaptainService captainService;
    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final List<Notifier> notifiers;
    private final SimulatedClock clock;
    private final Random random;
    private final List<Ride> rides = new ArrayList<>();
    private boolean bankUpiOutage;

    public RideService(CaptainService captainService,
                       FareService fareService,
                       MatchingService matchingService,
                       PaymentService paymentService,
                       EarningsService earningsService,
                       List<Notifier> notifiers,
                       SimulatedClock clock,
                       Random random) {
        this.captainService = Objects.requireNonNull(captainService);
        this.fareService = Objects.requireNonNull(fareService);
        this.matchingService = Objects.requireNonNull(matchingService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.earningsService = Objects.requireNonNull(earningsService);
        this.notifiers = List.copyOf(Objects.requireNonNull(notifiers));
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
    }

    public void setBankUpiOutage(boolean bankUpiOutage) {
        this.bankUpiOutage = bankUpiOutage;
    }

    public boolean isBankUpiOutage() {
        return bankUpiOutage;
    }

    public List<Ride> getAllRides() {
        return Collections.unmodifiableList(rides);
    }

    public List<FareEstimate> showEstimates(Location pickup, Location drop) {
        LocalDateTime now = clock.now();
        int openNear = countOpenRequestsNear(pickup);
        return fareService.estimateAllVehicles(
                pickup,
                drop,
                now,
                openNear,
                type -> captainService.countFreeNear(pickup, type, now, MatchingService.MATCH_RADIUS_KM)
        );
    }

    public Ride bookRide(Customer customer,
                         Location pickup,
                         Location drop,
                         VehicleType vehicleType,
                         int passengers) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH, null);
    }

    public Ride bookRide(Customer customer,
                         Location pickup,
                         Location drop,
                         VehicleType vehicleType,
                         int passengers,
                         PaymentMethod paymentMethod) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null);
    }

    public Ride bookRide(Customer customer,
                         Location pickup,
                         Location drop,
                         VehicleType vehicleType,
                         int passengers,
                         PaymentMethod paymentMethod,
                         String couponCode) throws RideHailingException {
        if (!ServiceArea.contains(pickup) || !ServiceArea.contains(drop)) {
            throw new OutOfServiceAreaException("Pickup or drop is outside Chennai Metro service area");
        }
        double tripDistance = pickup.distanceTo(drop);
        if (tripDistance < MIN_TRIP_KM || tripDistance > MAX_TRIP_KM) {
            throw new InvalidBookingException(
                    String.format("Trip distance %.2f km must be between 0.5 km and 60 km", tripDistance));
        }
        for (Ride existing : customer.getRideHistory()) {
            if (existing.getStatus() == RideStatus.PAYMENT_PENDING) {
                throw new PaymentPendingException("Customer " + customer.getName()
                        + " has pending payment on " + existing.getId());
            }
            if (existing.getStatus().isActive()) {
                throw new ActiveRideExistsException("Customer " + customer.getName()
                        + " already has an active ride (" + existing.getId() + ")");
            }
        }
        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(vehicleType.getDisplayName()
                    + " carries up to " + vehicleType.getSeatCapacity() + " passengers (requested " + passengers + ")");
        }
        if (customer.getLocation().distanceTo(pickup) > MAX_PICKUP_DISTANCE_KM) {
            throw new InvalidBookingException(String.format("Pickup %s is %.2f km away from customer (> 1.0 km limit)",
                    pickup.getName(), customer.getLocation().distanceTo(pickup)));
        }
        if (couponCode != null && !couponCode.isBlank()) {
            String normalized = couponCode.trim().toUpperCase();
            if (!FareService.COUPON_FIRSTRIDE.equals(normalized)) {
                throw new InvalidBookingException("Unknown coupon code: " + couponCode);
            }
            if (customer.hasUsedCoupon(normalized)) {
                throw new InvalidBookingException("Coupon " + normalized + " was already used by " + customer.getName());
            }
        }

        LocalDateTime now = clock.now();
        int openNear = countOpenRequestsNear(pickup);
        int freeSupply = captainService.countFreeNear(pickup, vehicleType, now, MatchingService.MATCH_RADIUS_KM);
        FareEstimate estimate = fareService.estimateForVehicle(vehicleType, pickup, drop, now, openNear, freeSupply);

        RideRequest request = new RideRequest(customer, pickup, drop, vehicleType, passengers, paymentMethod, couponCode, now);
        Ride ride = new Ride(request, estimate.getSurgeMultiplier(), estimate, random);
        rides.add(ride);
        customer.addRideToHistory(ride);
        dispatchNotification(customer, RideEvent.RIDE_BOOKED,
                "Ride " + ride.getId() + " booked (" + estimate + ")");
        return ride;
    }

    public Captain assignCaptain(Ride ride, List<String> offerLog)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        try {
            Captain captain = matchingService.dispatch(ride, captainService.getAllCaptains(), clock.now(), offerLog);
            dispatchNotification(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                    "Captain " + captain.getName() + " assigned. OTP: " + ride.revealOtpTo(ride.getRequest().getCustomer()));
            dispatchNotification(captain, RideEvent.CAPTAIN_ASSIGNED,
                    "Assigned ride " + ride.getId() + " at " + ride.getRequest().getPickup().getName());
            return captain;
        } catch (NoCaptainAvailableException ex) {
            dispatchNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED, ex.getMessage());
            throw ex;
        }
    }

    public void captainArrives(Ride ride) throws InvalidRideStatusException {
        if (ride.getCaptain() != null) {
            ride.getCaptain().reachPickup(ride.getRequest().getPickup());
        }
        ride.markArrived(clock.now());
        dispatchNotification(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain arrived at " + ride.getRequest().getPickup().getName());
    }

    public void startRide(Ride ride, String enteredOtp)
            throws InvalidRideStatusException, InvalidOtpException {
        LocalDateTime now = clock.now();
        double km = ride.getRequest().getPickup().distanceTo(ride.getCurrentDrop());
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(ride.getRequest().getPickup())
                || ServiceArea.isCongestedZone(ride.getCurrentDrop());
        long estMin = ride.getCaptain().getVehicle().travelMinutes(km, peak, congested);
        try {
            ride.start(enteredOtp, now, estMin);
            dispatchNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_STARTED,
                    "Trip started toward " + ride.getCurrentDrop().getName());
        } catch (InvalidOtpException ex) {
            if (ride.getStatus() == RideStatus.CANCELLED) {
                dispatchNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                        "Ride auto-cancelled after 3 invalid OTP attempts");
            }
            throw ex;
        }
    }

    public void changeDestination(Ride ride, Location newDrop) throws RideHailingException {
        if (!ServiceArea.contains(newDrop)) {
            throw new OutOfServiceAreaException("New destination is outside Chennai Metro service area");
        }
        LocalDateTime now = clock.now();
        double remKm = ride.getCurrentPosition().distanceTo(newDrop);
        boolean peak = ServiceArea.isPeakHour(now);
        boolean congested = ServiceArea.isCongestedZone(ride.getCurrentPosition())
                || ServiceArea.isCongestedZone(newDrop);
        long remMin = ride.getCaptain().getVehicle().travelMinutes(remKm, peak, congested);
        ride.changeDestination(newDrop, now, remMin);
        dispatchNotification(ride.getRequest().getCustomer(), RideEvent.DESTINATION_CHANGED,
                "Destination updated to " + newDrop.getName());
    }

    public void endEarly(Ride ride) throws InvalidRideStatusException {
        ride.endEarly(clock.now());
    }

    public FareReceipt completeTripAndGenerateReceipt(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        ride.reachDestination(now);
        long tripMinutes = Math.max(1L, Duration.between(ride.getStartedAt(), now).toMinutes());
        long waitMinutes = ride.getArrivedAt() == null
                ? 0L
                : Math.max(0L, Duration.between(ride.getArrivedAt(), ride.getStartedAt()).toMinutes());

        FareReceipt receipt = fareService.buildFinalReceipt(
                ride.getCaptain().getVehicle(),
                ride.actualDistanceKm(),
                tripMinutes,
                ride.getSurgeMultiplier(),
                ride.getStartedAt(),
                waitMinutes,
                ride.getRequest().getCouponCode(),
                ride.getRequest().getCustomer().getOutstandingFees()
        );
        ride.attachReceipt(receipt);
        return receipt;
    }

    public PaymentStatus collectPayment(Ride ride, PaymentMethod method) throws RideHailingException {
        Payable payable = createPayable(ride, method);
        try {
            PaymentStatus status = paymentService.processPayment(ride, payable, earningsService, clock.now());
            if (status == PaymentStatus.SUCCESS) {
                dispatchNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_COMPLETED,
                        "Ride completed. Total: " + ride.getReceipt().getTotal());
                dispatchNotification(ride.getRequest().getCustomer(), RideEvent.PAYMENT_SUCCESS,
                        payable.resultMessage());
            } else {
                dispatchNotification(ride.getRequest().getCustomer(), RideEvent.PAYMENT_FAILED,
                        payable.resultMessage());
            }
            return status;
        } catch (RideHailingException ex) {
            dispatchNotification(ride.getRequest().getCustomer(), RideEvent.PAYMENT_FAILED, ex.getMessage());
            throw ex;
        }
    }

    public void cancelByCustomer(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        Money fee = Money.ZERO;
        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED && ride.getAssignedAt() != null) {
            long minsSinceAssign = Duration.between(ride.getAssignedAt(), now).toMinutes();
            if (minsSinceAssign > FREE_CANCEL_MINUTES) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }
        Captain assignedCaptain = ride.getCaptain();
        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, now);
        if (assignedCaptain != null) {
            if (!fee.isZero()) {
                ride.getRequest().getCustomer().addOutstandingFee(
                        new OutstandingFee("Late cancellation fee (" + ride.getId() + ")", fee, assignedCaptain, now));
            }
            assignedCaptain.releaseCancelledRide(now);
        }
        dispatchNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled by customer. Fee: " + fee);
    }

    public void cancelNoShowByCaptain(Ride ride) throws InvalidRideStatusException {
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED || ride.getArrivedAt() == null) {
            throw new InvalidRideStatusException("No-show requires CAPTAIN_ARRIVED");
        }
        LocalDateTime now = clock.now();
        long waited = Duration.between(ride.getArrivedAt(), now).toMinutes();
        if (waited < NO_SHOW_WAIT_MINUTES) {
            throw new InvalidRideStatusException("Captain must wait at least 5 minutes for no-show (waited " + waited + " min)");
        }
        Captain captain = ride.getCaptain();
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();
        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, now);
        ride.getRequest().getCustomer().addOutstandingFee(
                new OutstandingFee("Customer no-show fee (" + ride.getId() + ")", fee, captain, now));
        captain.releaseCancelledRide(now);
        dispatchNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "No-show cancellation for " + ride.getId() + ". Fee " + fee + " added to next ride");
    }

    public void cancelByCaptain(Ride ride) throws InvalidRideStatusException {
        if (ride.getCaptain() == null) {
            throw new InvalidRideStatusException("No captain assigned to cancel");
        }
        Captain captain = ride.getCaptain();
        LocalDateTime now = clock.now();
        ride.reopenForRematch(captain, now);
        captain.releaseCancelledRide(now);
    }

    private Payable createPayable(Ride ride, PaymentMethod method) {
        return switch (method) {
            case CASH -> new CashPayment(ride.getCaptain());
            case UPI -> new UpiPayment(ride.getRequest().getCustomer(), bankUpiOutage, random);
            case WALLET -> new WalletPayment(ride.getRequest().getCustomer());
        };
    }

    private int countOpenRequestsNear(Location pickup) {
        int count = 0;
        for (Ride r : rides) {
            if (r.getStatus() == RideStatus.REQUESTED && r.getRequest().getPickup().isWithinKm(pickup, 2.0)) {
                count++;
            }
        }
        return count;
    }

    private void dispatchNotification(User recipient, RideEvent event, String message) {
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(recipient, event, message);
            }
        }
    }
}

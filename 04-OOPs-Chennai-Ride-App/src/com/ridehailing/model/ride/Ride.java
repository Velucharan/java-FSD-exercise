package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ride aggregate with encapsulated state transitions through lifecycle methods.
 */
public class Ride {

    private static final AtomicInteger COUNTER = new AtomicInteger(5001);
    private static final double ARRIVAL_RADIUS_METERS = 100.0;
    private static final int MAX_OTP_ATTEMPTS = 3;

    private final String id;
    private final RideRequest request;
    private final BigDecimal surgeMultiplier;
    private final FareEstimate fareEstimate;
    private final String otp;

    private RideStatus status;
    private Captain captain;
    private LocalDateTime assignedAt;
    private LocalDateTime expectedArrivalAt;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime expectedDropAt;
    private LocalDateTime completedAt;

    private Location currentDrop;
    private Location currentPosition;
    private Location legStartLocation;
    private double completedDistanceKm;
    private boolean routeChanged;
    private boolean destinationReached;
    private int wrongOtpAttempts;

    private CancellationReason cancellationReason;
    private Money cancellationFee = Money.ZERO;
    private FareReceipt receipt;
    private PaymentMethod paidWith;
    private boolean customerRated;
    private boolean captainRated;

    private final Set<String> excludedCaptainIds = new HashSet<>();
    private final List<TimelineEntry> timeline = new ArrayList<>();

    public Ride(RideRequest request, BigDecimal surgeMultiplier, FareEstimate fareEstimate, Random random) {
        this.id = "RIDE-" + COUNTER.getAndIncrement();
        this.request = Objects.requireNonNull(request, "Request cannot be null");
        this.surgeMultiplier = Objects.requireNonNull(surgeMultiplier, "Surge multiplier cannot be null");
        this.fareEstimate = Objects.requireNonNull(fareEstimate, "Fare estimate cannot be null");
        int otpNum = 1000 + Objects.requireNonNull(random, "Random cannot be null").nextInt(9000);
        this.otp = String.valueOf(otpNum);
        this.currentDrop = request.getDrop();
        this.currentPosition = request.getPickup();
        this.legStartLocation = request.getPickup();
        this.status = RideStatus.REQUESTED;
        this.timeline.add(new TimelineEntry(request.getRequestedAt(), RideStatus.REQUESTED,
                "Requested " + request.getVehicleType().getDisplayName()
                        + " from " + request.getPickup().getName()
                        + " to " + request.getDrop().getName()
                        + " (Surge " + surgeMultiplier + "x)"));
    }

    public String getId() {
        return id;
    }

    public RideRequest getRequest() {
        return request;
    }

    public BigDecimal getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public FareEstimate getFareEstimate() {
        return fareEstimate;
    }

    public RideStatus getStatus() {
        return status;
    }

    public Captain getCaptain() {
        return captain;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public LocalDateTime getArrivedAt() {
        return arrivedAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getExpectedDropAt() {
        return expectedDropAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public Location getCurrentDrop() {
        return currentDrop;
    }

    public Location getCurrentPosition() {
        return currentPosition;
    }

    public boolean isRouteChanged() {
        return routeChanged;
    }

    public boolean isDestinationReached() {
        return destinationReached;
    }

    public CancellationReason getCancellationReason() {
        return cancellationReason;
    }

    public Money getCancellationFee() {
        return cancellationFee;
    }

    public FareReceipt getReceipt() {
        return receipt;
    }

    public PaymentMethod getPaidWith() {
        return paidWith;
    }

    public boolean isCustomerRated() {
        return customerRated;
    }

    public boolean isCaptainRated() {
        return captainRated;
    }

    public Set<String> getExcludedCaptainIds() {
        return Collections.unmodifiableSet(excludedCaptainIds);
    }

    public void excludeCaptain(String captainId) {
        if (captainId != null) {
            excludedCaptainIds.add(captainId);
        }
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public void assignCaptain(Captain captain, LocalDateTime at, LocalDateTime eta)
            throws InvalidRideStatusException {
        if (status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException("Cannot assign captain in status " + status);
        }
        Objects.requireNonNull(captain, "Captain cannot be null");
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle type mismatch");
        }
        this.captain = captain;
        this.assignedAt = Objects.requireNonNull(at);
        this.expectedArrivalAt = Objects.requireNonNull(eta);
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        this.timeline.add(new TimelineEntry(at, status,
                "Assigned Capt. " + captain.getName() + " (" + captain.getVehicle().getRegistrationNumber() + ")"));
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Captain can arrive only from CAPTAIN_ASSIGNED, current: " + status);
        }
        if (at.isBefore(expectedArrivalAt)) {
            throw new InvalidRideStatusException("Captain cannot arrive before ETA (" + expectedArrivalAt + ") - no teleporting");
        }
        if (!captain.getLocation().isWithinMeters(request.getPickup(), ARRIVAL_RADIUS_METERS)) {
            throw new InvalidRideStatusException("Captain is not within 100 m of pickup");
        }
        this.arrivedAt = at;
        this.status = RideStatus.CAPTAIN_ARRIVED;
        this.timeline.add(new TimelineEntry(at, status, "Captain arrived at " + request.getPickup().getName()));
    }

    public String revealOtpTo(Customer caller) {
        if (!request.getCustomer().equals(caller)) {
            throw new IllegalArgumentException("Only the ride's own customer may view the OTP");
        }
        return otp;
    }

    public void start(String enteredOtp, LocalDateTime at, long estimatedTripMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        if (status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot start ride unless CAPTAIN_ARRIVED, current: " + status);
        }
        if (!Objects.equals(otp, enteredOtp)) {
            wrongOtpAttempts++;
            int left = MAX_OTP_ATTEMPTS - wrongOtpAttempts;
            if (left <= 0) {
                this.status = RideStatus.CANCELLED;
                this.cancellationReason = CancellationReason.OTP_FAILED;
                this.cancellationFee = Money.ZERO;
                this.timeline.add(new TimelineEntry(at, RideStatus.CANCELLED,
                        "Auto-cancelled after 3 failed OTP attempts (₹0.00 fee)"));
                if (captain != null) {
                    captain.releaseCancelledRide(at);
                }
                throw new InvalidOtpException("Wrong OTP 3 times - ride auto-cancelled", 0);
            }
            this.timeline.add(new TimelineEntry(at, status,
                    "Wrong OTP entered (attempt " + wrongOtpAttempts + ", " + left + " left)"));
            throw new InvalidOtpException("Invalid OTP entered", left);
        }

        this.startedAt = Objects.requireNonNull(at);
        this.expectedDropAt = at.plusMinutes(Math.max(1L, estimatedTripMinutes));
        this.currentPosition = request.getPickup();
        this.legStartLocation = request.getPickup();
        this.status = RideStatus.IN_PROGRESS;
        this.timeline.add(new TimelineEntry(at, status, "OTP verified, trip started toward " + currentDrop.getName()));
    }

    public void moveVehicleTo(Location newPosition, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Vehicle position updates require IN_PROGRESS ride");
        }
        this.currentPosition = Objects.requireNonNull(newPosition);
        if (captain != null) {
            captain.updatePositionDuringRide(newPosition);
        }
        this.timeline.add(new TimelineEntry(at, status, "En route passing " + newPosition.getName()));
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long remainingMinutes)
            throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Destination can only change while IN_PROGRESS");
        }
        if (routeChanged) {
            throw new InvalidRideStatusException("Destination can only be changed once per ride");
        }
        this.completedDistanceKm += legStartLocation.distanceTo(currentPosition);
        this.legStartLocation = currentPosition;
        this.currentDrop = Objects.requireNonNull(newDrop);
        this.expectedDropAt = at.plusMinutes(Math.max(1L, remainingMinutes));
        this.routeChanged = true;
        this.timeline.add(new TimelineEntry(at, status,
                "Destination changed mid-trip from " + currentPosition.getName() + " to " + newDrop.getName()));
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Can end early only while IN_PROGRESS");
        }
        this.currentDrop = currentPosition;
        this.expectedDropAt = at;
        this.timeline.add(new TimelineEntry(at, status, "Customer requested early drop at " + currentPosition.getName()));
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Can reach destination only while IN_PROGRESS");
        }
        if (at.isBefore(expectedDropAt)) {
            throw new InvalidRideStatusException("Cannot reach destination before expected time (" + expectedDropAt + ") - no teleporting");
        }
        this.completedDistanceKm += legStartLocation.distanceTo(currentDrop);
        this.legStartLocation = currentDrop;
        this.currentPosition = currentDrop;
        this.destinationReached = true;
        if (captain != null) {
            captain.updatePositionDuringRide(currentDrop);
        }
        this.timeline.add(new TimelineEntry(at, status,
                String.format("Arrived at destination %s (actual distance %.2f km)",
                        currentDrop.getName(), completedDistanceKm)));
    }

    public void attachReceipt(FareReceipt receipt) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot attach receipt in status " + status);
        }
        this.receipt = Objects.requireNonNull(receipt, "Receipt cannot be null");
    }

    public void markPaymentPending(LocalDateTime at, String note) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot mark PAYMENT_PENDING from " + status);
        }
        this.status = RideStatus.PAYMENT_PENDING;
        this.timeline.add(new TimelineEntry(at, status, note));
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        if (status == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Ride is already COMPLETED and cannot be paid or completed twice");
        }
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot complete ride from status " + status);
        }
        if (receipt == null) {
            throw new InvalidRideStatusException("Cannot complete ride without a FareReceipt");
        }
        this.paidWith = Objects.requireNonNull(method);
        this.completedAt = Objects.requireNonNull(at);
        this.status = RideStatus.COMPLETED;
        this.timeline.add(new TimelineEntry(at, status,
                "Ride completed & paid " + receipt.getTotal() + " via " + method));
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!status.canBeCancelled()) {
            throw new InvalidRideStatusException("Cannot cancel ride in status " + status);
        }
        if (!reason.isAllowedFor(party)) {
            throw new IllegalArgumentException(party + " cannot cancel with reason " + reason);
        }
        this.cancellationReason = reason;
        this.cancellationFee = Objects.requireNonNull(fee, "Fee cannot be null");
        this.status = RideStatus.CANCELLED;
        this.timeline.add(new TimelineEntry(at, status,
                "Cancelled (" + reason + " by " + party + ", fee: " + fee + ")"));
    }

    public void reopenForRematch(Captain cancellingCaptain, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED && status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Captain can only drop assigned/arrived ride");
        }
        excludeCaptain(cancellingCaptain.getId());
        this.captain = null;
        this.assignedAt = null;
        this.expectedArrivalAt = null;
        this.arrivedAt = null;
        this.status = RideStatus.REQUESTED;
        this.timeline.add(new TimelineEntry(at, RideStatus.REQUESTED,
                "Captain " + cancellingCaptain.getName() + " cancelled; returning to matching"));
    }

    public double actualDistanceKm() {
        if (destinationReached) {
            return completedDistanceKm;
        }
        return completedDistanceKm + legStartLocation.distanceTo(currentPosition);
    }

    public void markCustomerRated() {
        this.customerRated = true;
    }

    public void markCaptainRated() {
        this.captainRated = true;
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder();
        sb.append("Timeline for ").append(id).append('\n');
        for (TimelineEntry entry : timeline) {
            sb.append(entry).append('\n');
        }
        return sb.toString().trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ride other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

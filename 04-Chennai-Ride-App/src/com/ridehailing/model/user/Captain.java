package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

public class Captain extends User {

    private static final AtomicInteger COUNTER = new AtomicInteger(2001);
    public static final double DEFAULT_MAX_TRIP_KM = 60.0;
    public static final Money CASH_DUES_LIMIT = Money.of(500);

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private LocalDateTime freeSince;
    private String currentRideId;
    private int offersReceived;
    private int offersAccepted;

    public Captain(String name, String phone, Location initialLocation, Vehicle vehicle) {
        this(name, phone, initialLocation, vehicle, DEFAULT_MAX_TRIP_KM);
    }

    public Captain(String name, String phone, Location initialLocation, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, initialLocation, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO);
    }

    public Captain(String name,
                   String phone,
                   Location initialLocation,
                   Vehicle vehicle,
                   double maxPreferredTripKm,
                   int existingRatingCount,
                   int existingStarsPerRating,
                   Money openingDues) {
        super("CAP-" + COUNTER.getAndIncrement(), name, phone, initialLocation);
        if (maxPreferredTripKm <= 0) {
            throw new IllegalArgumentException("Max preferred trip km must be positive");
        }
        this.vehicle = Objects.requireNonNull(vehicle, "Vehicle cannot be null");
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = Objects.requireNonNull(openingDues, "Opening dues cannot be null");
        this.status = CaptainStatus.KYC_PENDING;
        for (int i = 0; i < existingRatingCount; i++) {
            receiveRating(existingStarsPerRating);
        }
    }

    @Override
    public String getRole() {
        return "Captain";
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public LocalDateTime getFreeSince() {
        return freeSince;
    }

    public String getCurrentRideId() {
        return currentRideId;
    }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC can only be verified when status is KYC_PENDING");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime at) throws CaptainNotEligibleException {
        Objects.requireNonNull(location, "Location cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException(getName() + " cannot go online from status " + status);
        }
        moveTo(location);
        this.freeSince = at;
        this.status = CaptainStatus.AVAILABLE;
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException(getName() + " cannot go offline while ON_RIDE");
        }
        if (status == CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC pending captain cannot go offline");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void acceptRide(String rideId, LocalDateTime at) throws CaptainBusyException {
        Objects.requireNonNull(rideId, "Ride ID cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException(getName() + " is not AVAILABLE (status: " + status + ")");
        }
        this.currentRideId = rideId;
        this.status = CaptainStatus.ON_RIDE;
        this.offersAccepted++;
    }

    public void reachPickup(Location pickupLocation) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to reach pickup");
        }
        moveTo(pickupLocation);
    }

    public void updatePositionDuringRide(Location location) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to update position");
        }
        moveTo(location);
    }

    public void finishRide(Location dropLocation, LocalDateTime at) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to finish ride");
        }
        moveTo(dropLocation);
        this.currentRideId = null;
        this.freeSince = Objects.requireNonNull(at, "Time cannot be null");
        this.status = CaptainStatus.AVAILABLE;
    }

    public void releaseCancelledRide(LocalDateTime at) {
        if (status == CaptainStatus.ON_RIDE) {
            this.currentRideId = null;
            this.freeSince = Objects.requireNonNull(at, "Time cannot be null");
            this.status = CaptainStatus.AVAILABLE;
        }
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public int getOffersReceived() {
        return offersReceived;
    }

    public int getOffersAccepted() {
        return offersAccepted;
    }

    public double getAcceptanceRate() {
        if (offersReceived == 0) {
            return 0.0;
        }
        return (offersAccepted * 100.0) / offersReceived;
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_LIMIT);
    }

    public void addCashDues(Money amount) {
        Objects.requireNonNull(amount, "Dues amount cannot be null");
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public Money settleDues() {
        Money settled = this.duesOwed;
        this.duesOwed = Money.ZERO;
        return settled;
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }
}

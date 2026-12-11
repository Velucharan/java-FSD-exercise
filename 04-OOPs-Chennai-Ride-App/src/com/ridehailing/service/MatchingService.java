package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MatchingService {

    public static final double MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    public String ineligibilityReason(Captain captain, Ride ride, LocalDateTime now) {
        Location pickup = ride.getRequest().getPickup();
        if (captain.getStatus() == CaptainStatus.KYC_PENDING) {
            return "KYC pending";
        }
        if (captain.getStatus() == CaptainStatus.OFFLINE) {
            return "offline";
        }
        if (!captain.getStatus().canReceiveOffers()) {
            return "busy (" + captain.getStatus() + ")";
        }
        if (captain.getFreeSince() == null || captain.getFreeSince().isAfter(now)) {
            return "not free until " + captain.getFreeSince();
        }
        if (captain.getVehicle().getType() != ride.getRequest().getVehicleType()) {
            return "wrong vehicle (" + captain.getVehicle().getType().getDisplayName() + ")";
        }
        double dist = captain.getLocation().distanceTo(pickup);
        if (dist > MATCH_RADIUS_KM) {
            return String.format("too far (%.1f km at %s)", dist, captain.getLocation().getName());
        }
        if (ride.getRequest().getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return "blocked for cash rides (owes " + captain.getDuesOwed() + ")";
        }
        if (ride.getExcludedCaptainIds().contains(captain.getId())) {
            return "excluded for this ride";
        }
        return null;
    }

    public Captain dispatch(Ride ride, List<Captain> allCaptains, LocalDateTime now, List<String> offerLog)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        Location pickup = ride.getRequest().getPickup();
        Location drop = ride.getRequest().getDrop();
        double tripDistanceKm = pickup.distanceTo(drop);

        List<Captain> eligible = new ArrayList<>();
        for (Captain captain : allCaptains) {
            String reason = ineligibilityReason(captain, ride, now);
            if (reason == null) {
                eligible.add(captain);
            } else if (offerLog != null && captain.getVehicle().getType() == ride.getRequest().getVehicleType()) {
                offerLog.add("  Skipped " + captain.getName() + " (" + captain.getId() + "): " + reason);
            }
        }

        eligible.sort(Comparator
                .comparingDouble((Captain c) -> c.getLocation().distanceTo(pickup))
                .thenComparing(Captain::getId));

        int rejections = 0;
        for (Captain candidate : eligible) {
            candidate.recordOfferReceived();
            double captainDist = candidate.getLocation().distanceTo(pickup);
            if (tripDistanceKm > candidate.getMaxPreferredTripKm()) {
                rejections++;
                ride.excludeCaptain(candidate.getId());
                if (offerLog != null) {
                    offerLog.add(String.format("  Offered to %s (%.2f km away) -> REJECTED (trip %.2f km > max %.0f km)",
                            candidate.getName(), captainDist, tripDistanceKm, candidate.getMaxPreferredTripKm()));
                }
                if (rejections >= MAX_REJECTIONS) {
                    ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                            CancellationReason.Party.SYSTEM, Money.ZERO, now);
                    throw new NoCaptainAvailableException(
                            "Ride " + ride.getId() + " rejected by 3 captains — cancelled (NO_CAPTAIN_AVAILABLE)");
                }
                continue;
            }

            try {
                boolean peak = ServiceArea.isPeakHour(now);
                boolean congested = ServiceArea.isCongestedZone(candidate.getLocation())
                        || ServiceArea.isCongestedZone(pickup);
                long etaMin = candidate.getVehicle().travelMinutes(captainDist, peak, congested);
                candidate.acceptRide(ride.getId(), now);
                ride.assignCaptain(candidate, now, now.plusMinutes(etaMin));
                if (offerLog != null) {
                    offerLog.add(String.format("  Offered to %s (%.2f km away, ETA %d min) -> ACCEPTED",
                            candidate.getName(), captainDist, etaMin));
                }
                return candidate;
            } catch (CaptainBusyException ex) {
                if (offerLog != null) {
                    offerLog.add("  Offered to " + candidate.getName() + " -> busy");
                }
            }
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                CancellationReason.Party.SYSTEM, Money.ZERO, now);
        throw new NoCaptainAvailableException(
                "No eligible " + ride.getRequest().getVehicleType().getDisplayName()
                        + " captain found within " + MATCH_RADIUS_KM + " km for " + ride.getId());
    }
}

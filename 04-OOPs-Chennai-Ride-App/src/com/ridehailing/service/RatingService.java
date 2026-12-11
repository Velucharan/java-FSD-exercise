package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class RatingService {

    public void rateCaptain(Ride ride, int stars) throws InvalidRideStatusException {
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Can only rate a COMPLETED ride, current: " + ride.getStatus());
        }
        if (ride.isCaptainRated()) {
            throw new InvalidRideStatusException("Captain already rated for ride " + ride.getId());
        }
        ride.getCaptain().receiveRating(stars);
        ride.markCaptainRated();
    }

    public void rateCustomer(Ride ride, int stars) throws InvalidRideStatusException {
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Can only rate a COMPLETED ride, current: " + ride.getStatus());
        }
        if (ride.isCustomerRated()) {
            throw new InvalidRideStatusException("Customer already rated for ride " + ride.getId());
        }
        ride.getRequest().getCustomer().receiveRating(stars);
        ride.markCustomerRated();
    }

    public List<Captain> leaderboard(List<Captain> captains) {
        List<Captain> sorted = new ArrayList<>(captains);
        Comparator<Captain> byRatingThenCount = new Comparator<Captain>() {
            @Override
            public int compare(Captain a, Captain b) {
                int avgCmp = Double.compare(b.getAverageRating(), a.getAverageRating());
                if (avgCmp != 0) {
                    return avgCmp;
                }
                int countCmp = Integer.compare(b.getRatingCount(), a.getRatingCount());
                if (countCmp != 0) {
                    return countCmp;
                }
                return a.getId().compareTo(b.getId());
            }
        };
        sorted.sort(byRatingThenCount);
        return sorted;
    }

    public List<Captain> flaggedCaptains(List<Captain> captains) {
        List<Captain> flagged = new ArrayList<>();
        for (Captain captain : captains) {
            if (captain.isFlagged()) {
                flagged.add(captain);
            }
        }
        return flagged;
    }
}

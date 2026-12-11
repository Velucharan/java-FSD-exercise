package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.model.vehicle.VehicleType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class CaptainService {

    private final List<Captain> captains = new ArrayList<>();

    public void register(Captain captain) {
        Objects.requireNonNull(captain, "Captain cannot be null");
        if (!captains.contains(captain)) {
            captains.add(captain);
        }
    }

    public List<Captain> getAllCaptains() {
        return Collections.unmodifiableList(captains);
    }

    public int countFreeNear(Location pickup, VehicleType type, LocalDateTime now, double radiusKm) {
        int count = 0;
        for (Captain captain : captains) {
            if (captain.getStatus() == CaptainStatus.AVAILABLE
                    && captain.getVehicle().getType() == type
                    && captain.getFreeSince() != null
                    && !captain.getFreeSince().isAfter(now)
                    && captain.getLocation().isWithinKm(pickup, radiusKm)) {
                count++;
            }
        }
        return count;
    }
}

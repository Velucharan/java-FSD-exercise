package com.ridehailing.model.common;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Defines Chennai Metro bounds, hotspots, congested zones, peak hours and night hours.
 */
public final class ServiceArea {

    public static final double MIN_LAT = 12.80;
    public static final double MAX_LAT = 13.20;
    public static final double MIN_LON = 80.00;
    public static final double MAX_LON = 80.32;

    private static final double HOTSPOT_RADIUS_KM = 1.5;
    private static final double CONGESTION_RADIUS_KM = 3.0;

    private static final List<Location> HOTSPOTS = List.of(
            ChennaiPlaces.CHENNAI_CENTRAL,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.CHENNAI_AIRPORT
    );

    private static final List<Location> CONGESTED_ZONES = List.of(
            ChennaiPlaces.T_NAGAR,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.PERUNGUDI,
            ChennaiPlaces.SHOLINGANALLUR
    );

    private ServiceArea() {
    }

    public static boolean contains(Location location) {
        if (location == null) {
            return false;
        }
        return location.getLatitude() >= MIN_LAT
                && location.getLatitude() <= MAX_LAT
                && location.getLongitude() >= MIN_LON
                && location.getLongitude() <= MAX_LON;
    }

    public static boolean isHotspot(Location location) {
        return HOTSPOTS.stream().anyMatch(h -> location.isWithinKm(h, HOTSPOT_RADIUS_KM));
    }

    public static boolean isCongestedZone(Location location) {
        return CONGESTED_ZONES.stream().anyMatch(z -> location.isWithinKm(z, CONGESTION_RADIUS_KM));
    }

    public static boolean isPeakHour(LocalDateTime time) {
        int hour = time.getHour();
        return (hour >= 8 && hour < 11) || (hour >= 17 && hour < 21);
    }

    public static boolean isNightHour(LocalDateTime time) {
        int hour = time.getHour();
        return hour >= 23 || hour < 5;
    }
}

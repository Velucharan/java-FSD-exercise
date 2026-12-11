package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

public class FareService {

    public static final int FREE_WAITING_MINUTES = 3;
    public static final int NIGHT_CHARGE_PERCENT = 20;
    public static final String COUPON_FIRSTRIDE = "FIRSTRIDE";
    private static final Money FIRSTRIDE_MIN_TRIP = Money.of(100);
    private static final Money FIRSTRIDE_DISCOUNT = Money.of(50);
    private static final BigDecimal MAX_SURGE = new BigDecimal("2.0");

    private static final Map<VehicleType, Vehicle> RATE_CARDS = Map.of(
            VehicleType.BIKE, new Bike("TN-01-AA-0001", "RateCardBike"),
            VehicleType.AUTO, new Auto("TN-01-AA-0002", "RateCardAuto"),
            VehicleType.CAB_ECONOMY, new CabEconomy("TN-01-AA-0003", "RateCardCabEco"),
            VehicleType.CAB_PREMIUM, new CabPremium("TN-01-AA-0004", "RateCardCabPrem")
    );

    public BigDecimal calculateSurge(Location pickup,
                                     LocalDateTime at,
                                     int openRequestsNearPickup,
                                     int freeCaptainsNearPickup) {
        BigDecimal surge = BigDecimal.ONE;
        if (ServiceArea.isPeakHour(at)) {
            surge = surge.add(new BigDecimal("0.1"));
            if (ServiceArea.isHotspot(pickup)) {
                surge = surge.add(new BigDecimal("0.3"));
            }
        }
        int demand = openRequestsNearPickup + 1;
        int supply = freeCaptainsNearPickup;
        if (supply <= 0) {
            surge = surge.add(new BigDecimal("0.5"));
        } else if (demand > supply) {
            BigDecimal ratio = BigDecimal.valueOf(demand - supply)
                    .divide(BigDecimal.valueOf(supply), 6, RoundingMode.HALF_UP);
            surge = surge.add(new BigDecimal("0.25").multiply(ratio));
        }
        BigDecimal rounded = surge.setScale(1, RoundingMode.HALF_UP);
        return rounded.compareTo(MAX_SURGE) > 0 ? MAX_SURGE : rounded;
    }

    public FareEstimate estimateForVehicle(VehicleType type,
                                             Location pickup,
                                             Location drop,
                                             LocalDateTime at,
                                             int openRequestsNearPickup,
                                             int freeCaptainsNearPickup) {
        Vehicle template = RATE_CARDS.get(type);
        double km = pickup.distanceTo(drop);
        boolean peak = ServiceArea.isPeakHour(at);
        boolean congested = ServiceArea.isCongestedZone(pickup) || ServiceArea.isCongestedZone(drop);
        long minutes = template.travelMinutes(km, peak, congested);
        BigDecimal surge = calculateSurge(pickup, at, openRequestsNearPickup, freeCaptainsNearPickup);

        Money base = template.calculateBaseFare(km, minutes);
        Money surgeCharge = base.times(surge.subtract(BigDecimal.ONE).max(BigDecimal.ZERO));
        Money nightCharge = ServiceArea.isNightHour(at) ? base.plus(surgeCharge).percent(NIGHT_CHARGE_PERCENT) : Money.ZERO;
        Money subtotal = base.plus(surgeCharge).plus(nightCharge);
        Money estTotal = subtotal.plus(subtotal.percent(FareReceipt.GST_PERCENT));

        return new FareEstimate(type, km, minutes, surge, estTotal);
    }

    public List<FareEstimate> estimateAllVehicles(Location pickup,
                                                  Location drop,
                                                  LocalDateTime at,
                                                  int openRequestsNearPickup,
                                                  ToIntFunction<VehicleType> freeCaptainCountByType) {
        List<FareEstimate> estimates = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            int supply = freeCaptainCountByType.applyAsInt(type);
            estimates.add(estimateForVehicle(type, pickup, drop, at, openRequestsNearPickup, supply));
        }
        return estimates;
    }

    public FareReceipt buildFinalReceipt(Vehicle vehicle,
                                         double actualDistanceKm,
                                         long actualMinutes,
                                         BigDecimal surgeMultiplier,
                                         LocalDateTime tripStartedAt,
                                         long waitedMinutesAtPickup,
                                         String couponCode,
                                         List<OutstandingFee> previousFees) {
        Money fareBeforeSurge = vehicle.calculateBaseFare(actualDistanceKm, actualMinutes);
        long chargeableWait = Math.max(0L, waitedMinutesAtPickup - FREE_WAITING_MINUTES);
        Money waitingCharge = Money.of(chargeableWait);

        BigDecimal surgeDelta = surgeMultiplier.subtract(BigDecimal.ONE).max(BigDecimal.ZERO);
        Money surgeCharge = fareBeforeSurge.times(surgeDelta);

        Money nightCharge = ServiceArea.isNightHour(tripStartedAt)
                ? fareBeforeSurge.plus(surgeCharge).percent(NIGHT_CHARGE_PERCENT)
                : Money.ZERO;

        Money tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);

        String appliedCoupon = null;
        Money discount = Money.ZERO;
        if (COUPON_FIRSTRIDE.equalsIgnoreCase(couponCode) && !tripFare.isLessThan(FIRSTRIDE_MIN_TRIP)) {
            Money headroomAboveMin = tripFare.isGreaterThan(vehicle.minimumFare())
                    ? tripFare.minus(vehicle.minimumFare())
                    : Money.ZERO;
            discount = FIRSTRIDE_DISCOUNT.min(headroomAboveMin);
            if (!discount.isZero()) {
                appliedCoupon = COUPON_FIRSTRIDE;
            }
        }

        return new FareReceipt(
                actualDistanceKm,
                actualMinutes,
                surgeMultiplier,
                fareBeforeSurge,
                waitingCharge,
                surgeCharge,
                nightCharge,
                appliedCoupon,
                discount,
                previousFees
        );
    }

    public Vehicle templateFor(VehicleType type) {
        return RATE_CARDS.get(type);
    }
}

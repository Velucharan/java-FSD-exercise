package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable fare receipt that calculates tripFare, subtotal, 5% GST and total directly from line items.
 */
public final class FareReceipt {

    public static final int GST_PERCENT = 5;

    private final double actualDistanceKm;
    private final long actualMinutes;
    private final BigDecimal surgeMultiplier;
    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money tripFare;
    private final String couponApplied;
    private final Money couponDiscount;
    private final List<OutstandingFee> previousFees;
    private final Money previousFeesTotal;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(double actualDistanceKm,
                       long actualMinutes,
                       BigDecimal surgeMultiplier,
                       Money fareBeforeSurge,
                       Money waitingCharge,
                       Money surgeCharge,
                       Money nightCharge,
                       String couponApplied,
                       Money couponDiscount,
                       List<OutstandingFee> previousFees) {
        this.actualDistanceKm = actualDistanceKm;
        this.actualMinutes = actualMinutes;
        this.surgeMultiplier = Objects.requireNonNull(surgeMultiplier, "Surge multiplier cannot be null");
        this.fareBeforeSurge = Objects.requireNonNull(fareBeforeSurge, "Fare before surge cannot be null");
        this.waitingCharge = Objects.requireNonNull(waitingCharge, "Waiting charge cannot be null");
        this.surgeCharge = Objects.requireNonNull(surgeCharge, "Surge charge cannot be null");
        this.nightCharge = Objects.requireNonNull(nightCharge, "Night charge cannot be null");
        this.couponApplied = couponApplied;
        this.couponDiscount = Objects.requireNonNull(couponDiscount, "Coupon discount cannot be null");
        this.previousFees = previousFees == null ? List.of() : List.copyOf(previousFees);

        this.tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);
        Money prevTotal = Money.ZERO;
        for (OutstandingFee fee : this.previousFees) {
            prevTotal = prevTotal.plus(fee.getAmount());
        }
        this.previousFeesTotal = prevTotal;
        this.subtotal = tripFare.minus(couponDiscount).plus(previousFeesTotal);
        this.gst = subtotal.percent(GST_PERCENT);
        this.total = subtotal.plus(gst);
    }

    public double getActualDistanceKm() {
        return actualDistanceKm;
    }

    public long getActualMinutes() {
        return actualMinutes;
    }

    public BigDecimal getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public Money getFareBeforeSurge() {
        return fareBeforeSurge;
    }

    public Money getWaitingCharge() {
        return waitingCharge;
    }

    public Money getSurgeCharge() {
        return surgeCharge;
    }

    public Money getNightCharge() {
        return nightCharge;
    }

    public Money getTripFare() {
        return tripFare;
    }

    public String getCouponApplied() {
        return couponApplied;
    }

    public Money getCouponDiscount() {
        return couponDiscount;
    }

    public List<OutstandingFee> getPreviousFees() {
        return Collections.unmodifiableList(previousFees);
    }

    public Money getPreviousFeesTotal() {
        return previousFeesTotal;
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getGst() {
        return gst;
    }

    public Money getTotal() {
        return total;
    }

    public Money getRideAmountNetOfCoupon() {
        return tripFare.minus(couponDiscount);
    }

    public String formatText() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("  Distance / Duration : %.2f km, %d min (Surge %sx)%n",
                actualDistanceKm, actualMinutes, surgeMultiplier));
        sb.append("  Base+Km+Time        : ").append(fareBeforeSurge).append('\n');
        sb.append("  Waiting Charge      : ").append(waitingCharge).append('\n');
        sb.append("  Surge Charge        : ").append(surgeCharge).append('\n');
        sb.append("  Night Charge (20%)  : ").append(nightCharge).append('\n');
        sb.append("  Trip Fare           : ").append(tripFare).append('\n');
        if (!couponDiscount.isZero()) {
            sb.append("  Coupon (").append(couponApplied).append(") : -").append(couponDiscount).append('\n');
        }
        if (!previousFeesTotal.isZero()) {
            sb.append("  Previous Fees       : ").append(previousFeesTotal).append('\n');
        }
        sb.append("  Subtotal            : ").append(subtotal).append('\n');
        sb.append("  GST (5%)            : ").append(gst).append('\n');
        sb.append("  TOTAL PAYABLE       : ").append(total);
        return sb.toString();
    }
}

package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tracks per-captain, per-day earnings and platform-wide double-entry balance invariants.
 */
public class EarningsService {

    public static final int COMMISSION_PERCENT = 20;

    public static class DayEarnings {
        private final String captainId;
        private final String captainName;
        private final LocalDate date;
        private Money rideEarnings = Money.ZERO;
        private Money feeEarnings = Money.ZERO;
        private Money commissionGenerated = Money.ZERO;
        private Money gstGenerated = Money.ZERO;
        private Money cashCollected = Money.ZERO;
        private Money digitalCollected = Money.ZERO;
        private int ridesCompleted;

        public DayEarnings(String captainId, String captainName, LocalDate date) {
            this.captainId = captainId;
            this.captainName = captainName;
            this.date = date;
        }

        public String getCaptainId() {
            return captainId;
        }

        public String getCaptainName() {
            return captainName;
        }

        public LocalDate getDate() {
            return date;
        }

        public Money getRideEarnings() {
            return rideEarnings;
        }

        public Money getFeeEarnings() {
            return feeEarnings;
        }

        public Money getTotalCaptainEarnings() {
            return rideEarnings.plus(feeEarnings);
        }

        public Money getCommissionGenerated() {
            return commissionGenerated;
        }

        public Money getGstGenerated() {
            return gstGenerated;
        }

        public Money getCashCollected() {
            return cashCollected;
        }

        public Money getDigitalCollected() {
            return digitalCollected;
        }

        public int getRidesCompleted() {
            return ridesCompleted;
        }
    }

    private final Map<String, Map<LocalDate, DayEarnings>> ledger = new LinkedHashMap<>();
    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalCommission = Money.ZERO;
    private Money totalGst = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    public void recordPayment(Ride ride, PaymentMethod method, LocalDateTime at) {
        FareReceipt receipt = ride.getReceipt();
        Captain rideCaptain = ride.getCaptain();
        LocalDate date = at.toLocalDate();

        Money rideNet = receipt.getRideAmountNetOfCoupon();
        Money rideCommission = rideNet.percent(COMMISSION_PERCENT);
        Money rideCaptainShare = rideNet.minus(rideCommission);

        DayEarnings captainDay = getOrCreate(rideCaptain, date);
        captainDay.rideEarnings = captainDay.rideEarnings.plus(rideCaptainShare);
        captainDay.commissionGenerated = captainDay.commissionGenerated.plus(rideCommission);
        captainDay.gstGenerated = captainDay.gstGenerated.plus(receipt.getGst());
        captainDay.ridesCompleted++;

        totalPaidByCustomers = totalPaidByCustomers.plus(receipt.getTotal());
        totalCaptainEarnings = totalCaptainEarnings.plus(rideCaptainShare);
        totalCommission = totalCommission.plus(rideCommission);
        totalGst = totalGst.plus(receipt.getGst());

        for (OutstandingFee fee : receipt.getPreviousFees()) {
            Money feeCommission = fee.getAmount().percent(COMMISSION_PERCENT);
            Money feeCaptainShare = fee.getAmount().minus(feeCommission);
            DayEarnings owedDay = getOrCreate(fee.getOwedToCaptain(), date);
            owedDay.feeEarnings = owedDay.feeEarnings.plus(feeCaptainShare);
            owedDay.commissionGenerated = owedDay.commissionGenerated.plus(feeCommission);
            totalCaptainEarnings = totalCaptainEarnings.plus(feeCaptainShare);
            totalCommission = totalCommission.plus(feeCommission);
        }

        if (method == PaymentMethod.CASH) {
            captainDay.cashCollected = captainDay.cashCollected.plus(receipt.getTotal());
            totalCashCollected = totalCashCollected.plus(receipt.getTotal());
            Money duesToAdd = receipt.getTotal().minus(rideCaptainShare);
            rideCaptain.addCashDues(duesToAdd);
        } else {
            captainDay.digitalCollected = captainDay.digitalCollected.plus(receipt.getTotal());
            totalDigitalCollected = totalDigitalCollected.plus(receipt.getTotal());
        }
    }

    private DayEarnings getOrCreate(Captain captain, LocalDate date) {
        return ledger
                .computeIfAbsent(captain.getId(), id -> new LinkedHashMap<>())
                .computeIfAbsent(date, d -> new DayEarnings(captain.getId(), captain.getName(), d));
    }

    public DayEarnings getDayEarnings(String captainId, LocalDate date) {
        Map<LocalDate, DayEarnings> byDate = ledger.get(captainId);
        return byDate == null ? null : byDate.get(date);
    }

    public Map<String, Map<LocalDate, DayEarnings>> getAllLedger() {
        return Collections.unmodifiableMap(ledger);
    }

    public Money getTotalPaidByCustomers() {
        return totalPaidByCustomers;
    }

    public Money getTotalCaptainEarnings() {
        return totalCaptainEarnings;
    }

    public Money getTotalCommission() {
        return totalCommission;
    }

    public Money getTotalGst() {
        return totalGst;
    }

    public Money getTotalCashCollected() {
        return totalCashCollected;
    }

    public Money getTotalDigitalCollected() {
        return totalDigitalCollected;
    }

    public boolean isBalanced() {
        Money splitSum = totalCaptainEarnings.plus(totalCommission).plus(totalGst);
        Money tenderSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(splitSum) && totalPaidByCustomers.equals(tenderSum);
    }
}

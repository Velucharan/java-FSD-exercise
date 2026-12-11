package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class Customer extends User {

    private static final AtomicInteger COUNTER = new AtomicInteger(1001);
    private static final Money MAX_TOP_UP = Money.of(10000);

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory = new ArrayList<>();
    private final List<OutstandingFee> outstandingFees = new ArrayList<>();
    private final Set<String> usedCoupons = new HashSet<>();

    public Customer(String name, String phone, Location initialLocation, String upiId) {
        this(name, phone, initialLocation, upiId, Money.ZERO);
    }

    public Customer(String name, String phone, Location initialLocation, String upiId, Money openingWalletBalance) {
        super("CUS-" + COUNTER.getAndIncrement(), name, phone, initialLocation);
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("UPI ID must contain '@': " + upiId);
        }
        this.upiId = upiId.trim();
        this.walletBalance = Objects.requireNonNull(openingWalletBalance, "Opening wallet balance cannot be null");
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void topUpWallet(Money amount) {
        if (amount == null || amount.isZero()) {
            throw new IllegalArgumentException("Top-up amount must be positive");
        }
        if (amount.isGreaterThan(MAX_TOP_UP)) {
            throw new IllegalArgumentException("Top-up cannot exceed ₹10,000.00 per transaction");
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        Objects.requireNonNull(amount, "Debit amount cannot be null");
        if (walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public void moveCustomerTo(Location location) {
        moveTo(location);
    }

    public void addRideToHistory(Ride ride) {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (!rideHistory.contains(ride)) {
            rideHistory.add(ride);
        }
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        outstandingFees.add(Objects.requireNonNull(fee, "Outstanding fee cannot be null"));
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public Money totalOutstandingFees() {
        Money sum = Money.ZERO;
        for (OutstandingFee fee : outstandingFees) {
            sum = sum.plus(fee.getAmount());
        }
        return sum;
    }

    public List<OutstandingFee> consumeOutstandingFees() {
        List<OutstandingFee> consumed = new ArrayList<>(outstandingFees);
        outstandingFees.clear();
        return consumed;
    }

    public boolean hasUsedCoupon(String couponCode) {
        return couponCode != null && usedCoupons.contains(couponCode.trim().toUpperCase());
    }

    public void markCouponUsed(String couponCode) {
        if (couponCode != null && !couponCode.isBlank()) {
            usedCoupons.add(couponCode.trim().toUpperCase());
        }
    }
}

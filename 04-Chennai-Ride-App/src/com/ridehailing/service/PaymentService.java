package com.ridehailing.service;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;

import java.time.LocalDateTime;

public class PaymentService {

    /**
     * Collects payment using dynamic dispatch on Payable.pay(Money) without instanceof checks.
     */
    public PaymentStatus processPayment(Ride ride,
                                        Payable payable,
                                        EarningsService earningsService,
                                        LocalDateTime at) throws RideHailingException {
        if (ride.getStatus() == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " is already COMPLETED");
        }
        FareReceipt receipt = ride.getReceipt();
        if (receipt == null) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " has no FareReceipt yet");
        }

        PaymentStatus status;
        try {
            status = payable.pay(receipt.getTotal());
        } catch (InsufficientWalletBalanceException ex) {
            ride.markPaymentPending(at, ex.getMessage());
            throw ex;
        }

        if (status != PaymentStatus.SUCCESS) {
            ride.markPaymentPending(at, payable.resultMessage());
            return status;
        }

        ride.complete(payable.method(), at);
        ride.getRequest().getCustomer().consumeOutstandingFees();
        if (receipt.getCouponApplied() != null) {
            ride.getRequest().getCustomer().markCouponUsed(receipt.getCouponApplied());
        }
        ride.getRequest().getCustomer().moveCustomerTo(ride.getCurrentDrop());
        ride.getCaptain().finishRide(ride.getCurrentDrop(), at);
        earningsService.recordPayment(ride, payable.method(), at);
        return PaymentStatus.SUCCESS;
    }
}

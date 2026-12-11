package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.Objects;
import java.util.Random;

public class UpiPayment implements Payable {

    private final Customer customer;
    private final boolean bankOutageActive;
    private final Random random;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Pending UPI payment";

    public UpiPayment(Customer customer, boolean bankOutageActive, Random random) {
        this.customer = Objects.requireNonNull(customer, "Customer cannot be null");
        this.bankOutageActive = bankOutageActive;
        this.random = Objects.requireNonNull(random, "Random cannot be null");
    }

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("UpiPayment can only be used once");
        }
        Objects.requireNonNull(amount, "Amount cannot be null");
        if (bankOutageActive) {
            this.status = PaymentStatus.FAILED;
            this.resultMessage = "UPI bank outage for " + customer.getUpiId() + " (" + amount + " unpaid)";
            return status;
        }
        StringBuilder ref = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            ref.append(random.nextInt(10));
        }
        this.status = PaymentStatus.SUCCESS;
        this.resultMessage = "UPI paid " + amount + " from " + customer.getUpiId() + " (Ref: " + ref + ")";
        return status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return resultMessage;
    }
}

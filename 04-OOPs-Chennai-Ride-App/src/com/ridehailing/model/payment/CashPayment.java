package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.util.Objects;

public class CashPayment implements Payable {

    private final Captain collectingCaptain;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Pending cash collection";

    public CashPayment(Captain collectingCaptain) {
        this.collectingCaptain = Objects.requireNonNull(collectingCaptain, "Captain cannot be null");
    }

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("CashPayment can only be used once");
        }
        Objects.requireNonNull(amount, "Amount cannot be null");
        this.status = PaymentStatus.SUCCESS;
        this.resultMessage = "Collected " + amount + " in cash by Captain " + collectingCaptain.getName();
        return status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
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

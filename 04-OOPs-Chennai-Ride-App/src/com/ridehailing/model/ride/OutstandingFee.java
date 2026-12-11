package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.time.LocalDateTime;
import java.util.Objects;

public final class OutstandingFee {

    private final String reason;
    private final Money amount;
    private final Captain owedToCaptain;
    private final LocalDateTime createdAt;

    public OutstandingFee(String reason, Money amount, Captain owedToCaptain, LocalDateTime createdAt) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reason cannot be blank");
        }
        this.reason = reason;
        this.amount = Objects.requireNonNull(amount, "Amount cannot be null");
        this.owedToCaptain = Objects.requireNonNull(owedToCaptain, "Captain cannot be null");
        this.createdAt = Objects.requireNonNull(createdAt, "Time cannot be null");
    }

    public String getReason() {
        return reason;
    }

    public Money getAmount() {
        return amount;
    }

    public Captain getOwedToCaptain() {
        return owedToCaptain;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return reason + " (" + amount + " -> Capt. " + owedToCaptain.getName() + ")";
    }
}

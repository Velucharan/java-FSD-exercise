package com.ridehailing.model.payment;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.Objects;

public class WalletPayment implements Payable {

    private final Customer customer;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String resultMessage = "Pending wallet debit";

    public WalletPayment(Customer customer) {
        this.customer = Objects.requireNonNull(customer, "Customer cannot be null");
    }

    @Override
    public PaymentStatus pay(Money amount) throws InsufficientWalletBalanceException {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("WalletPayment can only be used once");
        }
        Objects.requireNonNull(amount, "Amount cannot be null");
        try {
            customer.debitWallet(amount);
            this.status = PaymentStatus.SUCCESS;
            this.resultMessage = "Wallet debited " + amount + " (remaining balance: " + customer.getWalletBalance() + ")";
            return status;
        } catch (InsufficientWalletBalanceException ex) {
            this.status = PaymentStatus.FAILED;
            this.resultMessage = ex.getMessage();
            throw ex;
        }
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.WALLET;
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

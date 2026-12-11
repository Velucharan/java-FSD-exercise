package com.ridehailing.service;

import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class CustomerService {

    private final List<Customer> customers = new ArrayList<>();

    public void register(Customer customer) {
        Objects.requireNonNull(customer, "Customer cannot be null");
        if (!customers.contains(customer)) {
            customers.add(customer);
        }
    }

    public List<Customer> getAllCustomers() {
        return Collections.unmodifiableList(customers);
    }
}

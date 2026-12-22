package com.stockflow.customers;

public record CustomerResponse(Long id, String name, String email, String document) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(customer.getId(), customer.getName(), customer.getEmail(),
                customer.getDocument());
    }
}

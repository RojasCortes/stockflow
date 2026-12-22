package com.stockflow.customers;

import com.stockflow.shared.web.ConflictException;
import com.stockflow.shared.web.LikePattern;
import com.stockflow.shared.web.NotFoundException;
import com.stockflow.shared.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id"));

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(String search, int page, int size) {
        PageRequest request = PageRequest.of(page, size, BY_NAME);
        return PageResponse.from(
                search == null || search.isBlank()
                        ? customers.findAll(request)
                        : customers.search(LikePattern.contains(search), request),
                CustomerResponse::from);
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(long id) {
        return CustomerResponse.from(find(id));
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        String document = availableDocument(request.document(), null);
        return CustomerResponse.from(customers.save(
                new Customer(request.name().strip(), blankToNull(request.email()), document)));
    }

    @Transactional
    public CustomerResponse update(long id, CustomerRequest request) {
        Customer customer = find(id);
        String document = availableDocument(request.document(), id);
        customer.updateDetails(request.name().strip(), blankToNull(request.email()), document);
        return CustomerResponse.from(customer);
    }

    private Customer find(long id) {
        return customers.findById(id).orElseThrow(() -> new NotFoundException("customer.not-found"));
    }

    private String availableDocument(String requested, Long ownId) {
        String document = blankToNull(requested);
        if (document != null) {
            customers.findByDocument(document).filter(other -> !other.getId().equals(ownId)).ifPresent(other -> {
                throw new ConflictException("document", "customer.duplicate-document");
            });
        }
        return document;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}

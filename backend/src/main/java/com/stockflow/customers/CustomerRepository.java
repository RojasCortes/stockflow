package com.stockflow.customers;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByDocument(String document);

    /** @param pattern built with LikePattern */
    @Query("""
            select c from Customer c
            where lower(c.name) like :pattern escape '\\'
               or lower(c.email) like :pattern escape '\\'
               or lower(c.document) like :pattern escape '\\'
            """)
    Page<Customer> search(String pattern, Pageable pageable);
}

package com.stockflow.sales;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface SaleRepository extends JpaRepository<Sale, Long> {

    /** Null criteria do not filter. */
    @EntityGraph(attributePaths = {"customer", "user"})
    @Query("""
            select s from Sale s
            where (:customerId is null or s.customer.id = :customerId)
              and (:status is null or s.status = :status)
            """)
    Page<Sale> search(Long customerId, SaleStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "user", "items.product"})
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findWithItems(long id);

    /** Holds the sale until the transaction ends, so it cannot be cancelled twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findForUpdate(long id);
}

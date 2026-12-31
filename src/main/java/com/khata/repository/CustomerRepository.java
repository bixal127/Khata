package com.khata.repository;

import com.khata.domain.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

/** Every method takes the shop id. Do not use findById here: it would ignore the shop. */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdAndShopId(Long id, Long shopId);

    /** The patterns are for LIKE, with "!" in front of any % or _ that the user typed. */
    @Query("""
            select c from Customer c
            where c.shopId = :shopId
              and (lower(c.name) like lower(:namePattern) escape '!'
                   or c.phone like :phonePattern escape '!')
            order by c.name, c.id
            """)
    Page<Customer> search(Long shopId, String namePattern, String phonePattern, Pageable page);
}

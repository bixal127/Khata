package com.khata.repository;

import com.khata.domain.Customer;
import com.khata.dto.CustomerRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Every method takes the shop id, except findByShareToken, where the secret token is the permission.
 * Do not use findById here: it would ignore the shop.
 */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdAndShopId(Long id, Long shopId);

    Optional<Customer> findByShareToken(String shareToken);

    /** Used by search(). The patterns are for LIKE, with "!" in front of any % or _ that the user typed. */
    String MATCHES = """
             where c.shopId = :shopId
               and (lower(c.name) like lower(:namePattern) escape '!'
                    or c.phone like :phonePattern escape '!')
            """;

    /**
     * One query for the whole page, balances included. The left join keeps customers without
     * entries, and coalesce turns their empty sum into 0.
     */
    @Query(value = "select new com.khata.dto.CustomerRow(c.id, c.name, c.phone,"
            + " coalesce(sum(" + EntryRepository.SIGNED_AMOUNT + "), 0))"
            + " from Customer c left join Entry e on e.customerId = c.id"
            + MATCHES
            + " group by c.id, c.name, c.phone order by c.name, c.id",
            countQuery = "select count(c) from Customer c" + MATCHES)
    Page<CustomerRow> search(Long shopId, String namePattern, String phonePattern, Pageable page);

    /** The five customers with the highest balance. "having" keeps only those who owe something. */
    @Query("select new com.khata.dto.CustomerRow(c.id, c.name, c.phone, sum(" + EntryRepository.SIGNED_AMOUNT + "))"
            + " from Customer c join Entry e on e.customerId = c.id"
            + " where c.shopId = :shopId"
            + " group by c.id, c.name, c.phone"
            + " having sum(" + EntryRepository.SIGNED_AMOUNT + ") > 0"
            + " order by sum(" + EntryRepository.SIGNED_AMOUNT + ") desc, c.name, c.id"
            + " limit 5")
    List<CustomerRow> owingMost(Long shopId);
}

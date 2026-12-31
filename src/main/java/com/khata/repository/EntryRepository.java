package com.khata.repository;

import com.khata.domain.Entry;
import com.khata.dto.HistoryRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Every method takes the shop id. Do not use findById here: it would ignore the shop. */
public interface EntryRepository extends JpaRepository<Entry, Long> {

    /** What an entry does to the balance: udhaar adds, a payment takes away. */
    String SIGNED_AMOUNT = "case when e.type = com.khata.domain.EntryType.CREDIT then e.amount else -e.amount end";

    Optional<Entry> findByIdAndShopId(Long id, Long shopId);

    Optional<Entry> findByShopIdAndRequestKey(Long shopId, String requestKey);

    boolean existsByShopIdAndReversalOf(Long shopId, Long entryId);

    @Query("select coalesce(sum(" + SIGNED_AMOUNT + "), 0) from Entry e"
            + " where e.shopId = :shopId and e.customerId = :customerId")
    BigDecimal balance(Long shopId, Long customerId);

    /** The balance at the start of that day: entries of the day itself are not counted. */
    @Query("select coalesce(sum(" + SIGNED_AMOUNT + "), 0) from Entry e"
            + " where e.shopId = :shopId and e.customerId = :customerId and e.entryDate < :date")
    BigDecimal balanceBefore(Long shopId, Long customerId, LocalDate date);

    /**
     * Newest first. "over (order by ...)" makes the sum run from the oldest entry down to each row,
     * which gives the balance after that row. Entries of the same day keep the order they were added.
     * The left join finds the entry that reversed this one: at most one, because reversal_of is unique.
     */
    @Query("select new com.khata.dto.HistoryRow(e.id, e.type, e.amount, e.entryDate, e.note, e.reversalOf, r.id,"
            + " sum(" + SIGNED_AMOUNT + ") over (order by e.entryDate, e.id))"
            + " from Entry e left join Entry r on r.reversalOf = e.id"
            + " where e.shopId = :shopId and e.customerId = :customerId"
            + " order by e.entryDate desc, e.id desc")
    List<HistoryRow> history(Long shopId, Long customerId);

    /**
     * First the balance of each customer, then the sum of those above zero. Customers who paid in
     * advance are left out: their money does not make the others owe less.
     */
    @Query("select coalesce(sum(b.balance), 0)"
            + " from (select sum(" + SIGNED_AMOUNT + ") as balance from Entry e"
            + " where e.shopId = :shopId group by e.customerId) b"
            + " where b.balance > 0")
    BigDecimal totalOwed(Long shopId);

    /** Money really received that day: no reversals, and no payments that were reversed. */
    @Query("""
            select coalesce(sum(e.amount), 0) from Entry e
            where e.shopId = :shopId
              and e.type = com.khata.domain.EntryType.PAYMENT
              and e.entryDate = :date
              and e.reversalOf is null
              and not exists (select 1 from Entry r where r.reversalOf = e.id)
            """)
    BigDecimal collectedOn(Long shopId, LocalDate date);
}

package com.khata.service;

import com.khata.domain.Customer;
import com.khata.domain.Entry;
import com.khata.dto.EntryForm;
import com.khata.dto.HistoryRow;
import com.khata.dto.RecordedEntry;
import com.khata.exception.CannotReverseException;
import com.khata.exception.FutureDateException;
import com.khata.exception.NotFoundException;
import com.khata.repository.EntryRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class EntryService {

    private final EntryRepository entries;
    private final CustomerService customerService;
    private final Clock clock;

    public EntryService(EntryRepository entries, CustomerService customerService, Clock clock) {
        this.entries = entries;
        this.customerService = customerService;
        this.clock = clock;
    }

    /** Today in Nepal, wherever the server is. */
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public BigDecimal balance(Long shopId, Long customerId) {
        return entries.balance(shopId, customerId);
    }

    public List<HistoryRow> history(Long shopId, Long customerId) {
        return entries.history(shopId, customerId);
    }

    /**
     * Saves the entry. If this form was already sent, the unique request key makes the database
     * refuse the second one, and the entry saved the first time is returned.
     *
     * Do not put @Transactional here. save() runs in its own transaction, which is over when the
     * exception arrives, so the query after it gets a new one. Postgres refuses every query in a
     * transaction that has failed.
     */
    public RecordedEntry record(Long shopId, Long customerId, EntryForm form) {
        Customer customer = customerService.get(shopId, customerId);
        if (form.getEntryDate().isAfter(today())) {
            throw new FutureDateException();
        }
        String requestKey = form.getRequestKey().toString();
        Entry entry = new Entry(customer, form.getType(), form.getAmount(), form.getEntryDate(),
                cleanNote(form.getNote()), requestKey, LocalDateTime.now(clock));
        try {
            return new RecordedEntry(entries.save(entry), false);
        } catch (DataIntegrityViolationException ex) {
            Entry first = entries.findByShopIdAndRequestKey(shopId, requestKey)
                    .orElseThrow(() -> ex); // it failed for another reason
            return new RecordedEntry(first, true);
        }
    }

    /** The one way to load an entry. Another shop's entry is "not found", like a missing one. */
    public Entry get(Long shopId, Long entryId) {
        return entries.findByIdAndShopId(entryId, shopId)
                .orElseThrow(() -> new NotFoundException("Entry not found"));
    }

    /**
     * Fixes a mistake by adding the opposite entry, dated today. As in record(), the database has
     * the last word: reversal_of is unique, so a second reversal is refused even when two arrive
     * at the same moment. No @Transactional here, for the same reason as there.
     */
    public Entry reverse(Long shopId, Long entryId) {
        Entry original = get(shopId, entryId);
        if (original.getReversalOf() != null) {
            throw new CannotReverseException("A reversal cannot be reversed. Add a new entry instead.");
        }
        // The column needs a key. A random one is enough, because reversal_of already stops doubles.
        String requestKey = UUID.randomUUID().toString();
        try {
            return entries.save(Entry.reversing(original, today(), requestKey, LocalDateTime.now(clock)));
        } catch (DataIntegrityViolationException ex) {
            if (entries.existsByShopIdAndReversalOf(shopId, entryId)) {
                throw new CannotReverseException("This entry was already reversed.");
            }
            throw ex; // it failed for another reason
        }
    }

    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.strip();
    }
}

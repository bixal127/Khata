package com.khata.service;

import com.khata.domain.Customer;
import com.khata.domain.Entry;
import com.khata.dto.EntryForm;
import com.khata.dto.HistoryRow;
import com.khata.dto.RecordedEntry;
import com.khata.exception.FutureDateException;
import com.khata.repository.EntryRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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

    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.strip();
    }
}

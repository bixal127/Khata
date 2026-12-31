package com.khata.service;

import com.khata.domain.Customer;
import com.khata.dto.HistoryRow;
import com.khata.dto.Statement;
import com.khata.exception.StatementDatesException;
import com.khata.repository.EntryRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class StatementService {

    private final EntryRepository entries;
    private final CustomerService customerService;
    private final EntryService entryService;

    public StatementService(EntryRepository entries, CustomerService customerService, EntryService entryService) {
        this.entries = entries;
        this.customerService = customerService;
        this.entryService = entryService;
    }

    /** Both days are included. */
    public Statement create(Long shopId, Long customerId, LocalDate from, LocalDate to) {
        Customer customer = customerService.get(shopId, customerId);
        if (from.isAfter(to)) {
            throw new StatementDatesException("The first day of the statement must not be after the last day.");
        }
        if (to.isAfter(entryService.today())) {
            throw new StatementDatesException("The statement cannot end in the future.");
        }
        // The balance after each entry was worked out from the very first entry, so it already
        // includes the opening balance. Only the days outside the range are left out here.
        List<HistoryRow> rows = entryService.history(shopId, customerId).reversed().stream()
                .filter(row -> !row.date().isBefore(from) && !row.date().isAfter(to))
                .toList();
        return new Statement(customer.getName(), from, to,
                entries.balanceBefore(shopId, customerId, from),
                rows,
                entries.balanceBefore(shopId, customerId, to.plusDays(1)));
    }
}

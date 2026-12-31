package com.khata.service;

import com.khata.dto.Dashboard;
import com.khata.repository.CustomerRepository;
import com.khata.repository.EntryRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;

@Service
public class DashboardService {

    private final EntryRepository entries;
    private final CustomerRepository customers;
    private final Clock clock;

    public DashboardService(EntryRepository entries, CustomerRepository customers, Clock clock) {
        this.entries = entries;
        this.customers = customers;
        this.clock = clock;
    }

    /** Worked out from the entries every time. Nothing here is stored, so it cannot become wrong. */
    public Dashboard load(Long shopId) {
        return new Dashboard(
                entries.totalOwed(shopId),
                entries.collectedOn(shopId, LocalDate.now(clock)),
                customers.owingMost(shopId));
    }
}

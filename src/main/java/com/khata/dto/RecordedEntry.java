package com.khata.dto;

import com.khata.domain.Entry;

/** The saved entry. "duplicate" means the same form was sent before, so nothing new was added. */
public record RecordedEntry(Entry entry, boolean duplicate) {
}

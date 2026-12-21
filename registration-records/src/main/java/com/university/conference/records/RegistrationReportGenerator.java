package com.university.conference.records;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Turns registration records into CSV exports and per-session summaries. */
public class RegistrationReportGenerator {

    static final String CSV_HEADER = "record_id,participant_id,participant_name,email,session_id,registered_at";

    /** Renders records as CSV, one line per record, with a header line. */
    public String toCsv(List<RegistrationRecord> records) {
        StringBuilder csv = new StringBuilder(CSV_HEADER).append('\n');
        for (RegistrationRecord record : records) {
            csv.append(String.join(",",
                    escape(record.recordId()),
                    escape(record.participant().id()),
                    escape(record.participant().name()),
                    escape(record.participant().email()),
                    escape(record.sessionId()),
                    record.registeredAt().toString()))
                    .append('\n');
        }
        return csv.toString();
    }

    /** Counts registrations per session, ordered by session id. */
    public Map<String, Long> countBySession(List<RegistrationRecord> records) {
        return records.stream()
                .collect(Collectors.groupingBy(RegistrationRecord::sessionId, TreeMap::new, Collectors.counting()));
    }

    private static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }
}

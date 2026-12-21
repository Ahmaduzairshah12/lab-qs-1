package com.university.conference.records;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.university.conference.common.Participant;

class RegistrationReportGeneratorTest {

    private static final Instant NOW = Instant.parse("2026-03-01T09:00:00Z");

    private final RegistrationReportGenerator generator = new RegistrationReportGenerator();

    @Test
    void rendersCsvWithHeaderAndEscaping() {
        Participant participant = new Participant("P1", "Lovelace, Ada", "ada@uni.edu");
        List<RegistrationRecord> records = List.of(new RegistrationRecord("REG-000001", participant, "S1", NOW));

        String csv = generator.toCsv(records);

        assertEquals(RegistrationReportGenerator.CSV_HEADER + "\n"
                + "REG-000001,P1,\"Lovelace, Ada\",ada@uni.edu,S1,2026-03-01T09:00:00Z\n", csv);
    }

    @Test
    void countsRegistrationsPerSession() {
        Participant ada = new Participant("P1", "Ada", "ada@uni.edu");
        Participant alan = new Participant("P2", "Alan", "alan@uni.edu");
        List<RegistrationRecord> records = List.of(
                new RegistrationRecord("REG-1", ada, "S2", NOW),
                new RegistrationRecord("REG-2", ada, "S1", NOW),
                new RegistrationRecord("REG-3", alan, "S1", NOW));

        assertEquals(Map.of("S1", 2L, "S2", 1L), generator.countBySession(records));
    }
}

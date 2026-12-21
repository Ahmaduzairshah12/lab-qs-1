package com.university.conference.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.university.conference.common.RegistrationStatus;
import com.university.conference.records.InMemoryRegistrationRecordRepository;
import com.university.conference.records.RegistrationRecordRepository;
import com.university.conference.registration.DefaultRegistrationProcessor;
import com.university.conference.session.InMemorySessionService;
import com.university.conference.session.SessionService;

class ConcurrentRegistrationDemoTest {

    @Test
    void demoNeverOverbooksAndAccountsForEveryRequest() throws Exception {
        SessionService sessions = new InMemorySessionService();
        sessions.createSession("A", "Session A", 10);
        sessions.createSession("B", "Session B", 5);
        RegistrationRecordRepository records = new InMemoryRegistrationRecordRepository();
        DemoSettings settings = new DemoSettings(60, 3, 4, 8, 0, 5, 7L);

        DemoReport report = new ConcurrentRegistrationDemo(sessions,
                new DefaultRegistrationProcessor(sessions, records, Clock.systemUTC()), settings)
                .run(result -> { });

        assertTrue(report.capacityRespected());
        assertEquals(15, report.statusCounts().get(RegistrationStatus.CONFIRMED));
        assertEquals(15, records.count());
        long accounted = report.statusCounts().values().stream().mapToLong(Long::longValue).sum();
        assertEquals(report.results().size(), accounted);
        assertTrue(report.statusCounts().get(RegistrationStatus.DUPLICATE) > 0, "duplicates were generated");
    }

    @Test
    void appRunsEndToEndAndWritesCsv(@TempDir Path tempDir) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        Path csv = tempDir.resolve("records.csv");

        new EventRegistrationApp(new PrintStream(buffer, true, StandardCharsets.UTF_8))
                .run(new DemoSettings(80, 2, 4, 16, 0, 10, 1L), csv);

        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("OK: no session exceeded its capacity."), output);
        List<String> lines = Files.readAllLines(csv);
        assertTrue(lines.get(0).startsWith("record_id,"));
        assertTrue(lines.size() > 1);
    }
}

package com.university.conference.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.university.conference.common.Participant;
import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;
import com.university.conference.records.InMemoryRegistrationRecordRepository;
import com.university.conference.records.RegistrationRecordRepository;
import com.university.conference.session.InMemorySessionService;
import com.university.conference.session.SessionService;

class AsyncRegistrationServiceTest {

    private SessionService sessions;
    private RegistrationRecordRepository records;
    private AsyncRegistrationService service;

    @BeforeEach
    void setUp() {
        sessions = new InMemorySessionService();
        records = new InMemoryRegistrationRecordRepository();
        service = new AsyncRegistrationService(
                new DefaultRegistrationProcessor(sessions, records, Clock.systemUTC()), 8);
    }

    @AfterEach
    void tearDown() {
        service.close();
    }

    @Test
    @DisplayName("registerAsync completes on a pool thread with the result")
    void completesOnPoolThread() throws Exception {
        sessions.createSession("S1", "Cloud", 10);

        RegistrationResult result = service.registerAsync(RegistrationRequest.of(participant(1), "S1"))
                .get(5, TimeUnit.SECONDS);

        assertEquals(RegistrationStatus.CONFIRMED, result.status());
        assertTrue(result.processedBy().startsWith("async-registration-"), result.processedBy());
    }

    @Test
    @DisplayName("100 concurrent async registrations fill exactly 25 seats")
    void concurrentRegistrationsRespectCapacity() throws Exception {
        sessions.createSession("S1", "Cloud", 25);
        List<RegistrationRequest> requests = IntStream.rangeClosed(1, 100)
                .mapToObj(i -> RegistrationRequest.of(participant(i), "S1"))
                .toList();

        List<RegistrationResult> results = service.registerAllAsync(requests).get(10, TimeUnit.SECONDS);

        assertEquals(100, results.size());
        assertEquals(25, countStatus(results, RegistrationStatus.CONFIRMED));
        assertEquals(75, countStatus(results, RegistrationStatus.SESSION_FULL));
        assertEquals(25, records.findBySession("S1").size());
        assertEquals(0, sessions.findSession("S1").orElseThrow().getAvailableSeats());
    }

    @Test
    @DisplayName("one participant registers for several sessions in parallel")
    void registersForMultipleSessions() throws Exception {
        sessions.createSession("S1", "Cloud", 5);
        sessions.createSession("S2", "Security", 5);
        sessions.createSession("S3", "AI", 5);

        List<RegistrationResult> results = service
                .registerForSessionsAsync(participant(1), List.of("S1", "S2", "S3", "S1"))
                .get(5, TimeUnit.SECONDS);

        assertEquals(3, countStatus(results, RegistrationStatus.CONFIRMED));
        assertEquals(1, countStatus(results, RegistrationStatus.DUPLICATE));
        assertEquals(3, records.findByParticipant("P1").size());
    }

    @Test
    void rejectsNonPositiveThreadCount() {
        assertThrows(IllegalArgumentException.class, () -> new AsyncRegistrationService(request -> null, 0));
    }

    private static Participant participant(int i) {
        return new Participant("P" + i, "Participant " + i, "p" + i + "@uni.edu");
    }

    private static long countStatus(List<RegistrationResult> results, RegistrationStatus status) {
        return results.stream().filter(result -> result.status() == status).count();
    }
}

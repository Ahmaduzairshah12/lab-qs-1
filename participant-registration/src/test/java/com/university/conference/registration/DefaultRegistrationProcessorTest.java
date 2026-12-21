package com.university.conference.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.university.conference.common.Participant;
import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;
import com.university.conference.records.InMemoryRegistrationRecordRepository;
import com.university.conference.records.RegistrationRecord;
import com.university.conference.records.RegistrationRecordRepository;
import com.university.conference.session.InMemorySessionService;
import com.university.conference.session.SessionService;

class DefaultRegistrationProcessorTest {

    private static final Instant NOW = Instant.parse("2026-03-01T09:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final Participant ada = new Participant("P1", "Ada Lovelace", "ada@uni.edu");
    private final Participant alan = new Participant("P2", "Alan Turing", "alan@uni.edu");

    private SessionService sessions;
    private RegistrationRecordRepository records;
    private RegistrationProcessor processor;

    @BeforeEach
    void setUp() {
        sessions = new InMemorySessionService();
        records = new InMemoryRegistrationRecordRepository();
        processor = new DefaultRegistrationProcessor(sessions, records, FIXED_CLOCK);
        sessions.createSession("AI", "Applied AI", 1);
        sessions.createSession("SEC", "Cyber Security", 5);
    }

    @Test
    @DisplayName("valid registration is confirmed and recorded")
    void validRegistrationIsConfirmedAndRecorded() {
        RegistrationResult result = processor.process(RegistrationRequest.of(ada, "SEC"));

        assertEquals(RegistrationStatus.CONFIRMED, result.status());
        assertTrue(result.isSuccessful());
        assertEquals(1, records.count());
        RegistrationRecord record = records.findAll().get(0);
        assertEquals(ada, record.participant());
        assertEquals("SEC", record.sessionId());
        assertEquals(NOW, record.registeredAt());
    }

    @Test
    @DisplayName("duplicate registration is rejected and not recorded twice")
    void duplicateRegistrationIsRejected() {
        processor.process(RegistrationRequest.of(ada, "SEC"));

        RegistrationResult duplicate = processor.process(RegistrationRequest.of(ada, "SEC"));

        assertEquals(RegistrationStatus.DUPLICATE, duplicate.status());
        assertFalse(duplicate.isSuccessful());
        assertEquals(1, records.count());
        assertEquals(4, sessions.findSession("SEC").orElseThrow().getAvailableSeats());
    }

    @Test
    @DisplayName("registration is rejected when the session capacity is reached")
    void registrationRejectedWhenSessionFull() {
        processor.process(RegistrationRequest.of(ada, "AI"));

        RegistrationResult rejected = processor.process(RegistrationRequest.of(alan, "AI"));

        assertEquals(RegistrationStatus.SESSION_FULL, rejected.status());
        assertEquals(1, records.findBySession("AI").size());
    }

    @Test
    @DisplayName("registration for an unknown session is rejected")
    void unknownSessionIsRejected() {
        RegistrationResult result = processor.process(RegistrationRequest.of(ada, "NOPE"));

        assertEquals(RegistrationStatus.SESSION_NOT_FOUND, result.status());
        assertEquals(0, records.count());
    }

    @Test
    @DisplayName("a participant can register for multiple sessions")
    void participantCanRegisterForMultipleSessions() {
        processor.process(RegistrationRequest.of(ada, "AI"));
        processor.process(RegistrationRequest.of(ada, "SEC"));

        assertEquals(2, records.findByParticipant("P1").size());
    }

    @Test
    @DisplayName("the seat is released if the record cannot be stored")
    void releasesSeatWhenRecordingFails() {
        RegistrationRecordRepository failing = new InMemoryRegistrationRecordRepository() {
            @Override
            public RegistrationRecord create(Participant participant, String sessionId, Instant registeredAt) {
                throw new IllegalStateException("storage unavailable");
            }
        };
        RegistrationProcessor fragile = new DefaultRegistrationProcessor(sessions, failing, FIXED_CLOCK);

        assertThrows(IllegalStateException.class, () -> fragile.process(RegistrationRequest.of(ada, "AI")));
        assertEquals(1, sessions.findSession("AI").orElseThrow().getAvailableSeats());
        assertFalse(sessions.findSession("AI").orElseThrow().isRegistered("P1"));
    }
}

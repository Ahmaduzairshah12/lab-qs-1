package com.university.conference.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InMemorySessionServiceTest {

    private SessionService service;

    @BeforeEach
    void setUp() {
        service = new InMemorySessionService();
    }

    @Test
    void createsAndFindsSession() {
        service.createSession("S1", "Cloud Computing", 30);

        assertTrue(service.findSession("S1").isPresent());
        assertEquals("Cloud Computing", service.findSession("S1").orElseThrow().getTitle());
        assertTrue(service.findSession("missing").isEmpty());
        assertTrue(service.findSession(null).isEmpty());
    }

    @Test
    void rejectsDuplicateSessionId() {
        service.createSession("S1", "Cloud Computing", 30);

        assertThrows(IllegalStateException.class, () -> service.createSession("S1", "Other", 10));
    }

    @Test
    void listsSessionsOrderedById() {
        service.createSession("S2", "Security", 10);
        service.createSession("S1", "Cloud", 10);

        List<String> ids = service.listSessions().stream().map(ConferenceSession::getId).toList();

        assertEquals(List.of("S1", "S2"), ids);
    }

    @Test
    void delegatesReservationToSession() {
        service.createSession("S1", "Cloud", 1);

        assertEquals(SeatReservationOutcome.RESERVED, service.reserveSeat("S1", "P1"));
        assertEquals(SeatReservationOutcome.ALREADY_REGISTERED, service.reserveSeat("S1", "P1"));
        assertEquals(SeatReservationOutcome.SESSION_FULL, service.reserveSeat("S1", "P2"));
    }

    @Test
    void reportsUnknownSession() {
        assertEquals(SeatReservationOutcome.SESSION_NOT_FOUND, service.reserveSeat("nope", "P1"));
        assertFalse(service.cancelSeat("nope", "P1"));
    }

    @Test
    void cancelFreesSeatThroughService() {
        service.createSession("S1", "Cloud", 1);
        service.reserveSeat("S1", "P1");

        assertTrue(service.cancelSeat("S1", "P1"));
        assertEquals(SeatReservationOutcome.RESERVED, service.reserveSeat("S1", "P2"));
    }
}

package com.university.conference.session;

import java.util.List;
import java.util.Optional;

/**
 * Manages conference sessions and their seat capacity. Implementations must be thread-safe:
 * many registration workers call {@link #reserveSeat} at the same time.
 */
public interface SessionService {

    /**
     * Creates a new session.
     *
     * @throws IllegalStateException if a session with the same id already exists
     */
    ConferenceSession createSession(String id, String title, int capacity);

    Optional<ConferenceSession> findSession(String sessionId);

    /** Lists all sessions ordered by id. */
    List<ConferenceSession> listSessions();

    /** Reserves a seat, answering {@link SeatReservationOutcome#SESSION_NOT_FOUND} for an unknown session. */
    SeatReservationOutcome reserveSeat(String sessionId, String participantId);

    /** Cancels a reservation. Returns {@code false} if the session or reservation does not exist. */
    boolean cancelSeat(String sessionId, String participantId);
}

package com.university.conference.session;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe, in-memory {@link SessionService}. The session map is a {@link ConcurrentHashMap};
 * capacity and duplicate control are delegated to each {@link ConferenceSession}.
 */
public class InMemorySessionService implements SessionService {

    private final ConcurrentMap<String, ConferenceSession> sessions = new ConcurrentHashMap<>();

    @Override
    public ConferenceSession createSession(String id, String title, int capacity) {
        ConferenceSession session = new ConferenceSession(id, title, capacity);
        ConferenceSession existing = sessions.putIfAbsent(session.getId(), session);
        if (existing != null) {
            throw new IllegalStateException("Session already exists: " + session.getId());
        }
        return session;
    }

    @Override
    public Optional<ConferenceSession> findSession(String sessionId) {
        return sessionId == null ? Optional.empty() : Optional.ofNullable(sessions.get(sessionId));
    }

    @Override
    public List<ConferenceSession> listSessions() {
        return sessions.values().stream()
                .sorted(Comparator.comparing(ConferenceSession::getId))
                .toList();
    }

    @Override
    public SeatReservationOutcome reserveSeat(String sessionId, String participantId) {
        return findSession(sessionId)
                .map(session -> session.reserveSeat(participantId))
                .orElse(SeatReservationOutcome.SESSION_NOT_FOUND);
    }

    @Override
    public boolean cancelSeat(String sessionId, String participantId) {
        return findSession(sessionId)
                .map(session -> session.cancelSeat(participantId))
                .orElse(false);
    }
}

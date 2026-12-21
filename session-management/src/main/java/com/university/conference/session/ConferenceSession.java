package com.university.conference.session;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * A conference session with a fixed number of seats.
 *
 * <p><b>Thread safety.</b> Capacity is enforced with a fair {@link Semaphore} holding one permit per
 * free seat. The duplicate check, the permit acquisition and the insertion of the participant must
 * happen as one atomic step, otherwise two threads could both see "not registered" and both take a
 * seat for the same participant. A per-session {@link ReentrantLock} guards that step. Because each
 * session has its own lock, registrations for different sessions never block each other.
 */
public class ConferenceSession {

    private final String id;
    private final String title;
    private final int capacity;
    private final Semaphore seats;
    private final ReentrantLock lock = new ReentrantLock();
    private final Set<String> participantIds = new HashSet<>();

    public ConferenceSession(String id, String title, int capacity) {
        this.id = requireText(id, "id");
        this.title = requireText(title, "title");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Session capacity must be positive but was " + capacity);
        }
        this.capacity = capacity;
        this.seats = new Semaphore(capacity, true);
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public int getCapacity() {
        return capacity;
    }

    /**
     * Tries to reserve a seat for a participant. Never blocks waiting for a seat: a full session
     * answers {@link SeatReservationOutcome#SESSION_FULL} immediately.
     */
    public SeatReservationOutcome reserveSeat(String participantId) {
        Objects.requireNonNull(participantId, "participantId must not be null");
        return withLock(() -> {
            if (participantIds.contains(participantId)) {
                return SeatReservationOutcome.ALREADY_REGISTERED;
            }
            if (!seats.tryAcquire()) {
                return SeatReservationOutcome.SESSION_FULL;
            }
            participantIds.add(participantId);
            return SeatReservationOutcome.RESERVED;
        });
    }

    /** Releases the participant's seat. Returns {@code false} if they held no seat. */
    public boolean cancelSeat(String participantId) {
        return withLock(() -> {
            boolean removed = participantIds.remove(participantId);
            if (removed) {
                seats.release();
            }
            return removed;
        });
    }

    public boolean isRegistered(String participantId) {
        return withLock(() -> participantIds.contains(participantId));
    }

    public int getRegisteredCount() {
        return withLock(participantIds::size);
    }

    public int getAvailableSeats() {
        return seats.availablePermits();
    }

    private <T> T withLock(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, () -> "Session " + field + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("Session " + field + " must not be blank");
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return "ConferenceSession[id=" + id + ", title=" + title + ", capacity=" + capacity + "]";
    }
}

package com.university.conference.session;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A conference session with a fixed number of seats.
 */
public class ConferenceSession {

    private final String id;
    private final String title;
    private final int capacity;
    private final Semaphore seats;
    private final ReentrantLock lock = new ReentrantLock();
    private final Set<String> participants = new HashSet<>();

    public ConferenceSession(String id, String title, int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.id = id;
        this.title = title;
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

    public SeatReservationOutcome reserveSeat(String participantId) {
        lock.lock();
        try {
            if (participants.contains(participantId)) {
                return SeatReservationOutcome.ALREADY_REGISTERED;
            }
            if (!seats.tryAcquire()) {
                return SeatReservationOutcome.SESSION_FULL;
            }
            participants.add(participantId);
            return SeatReservationOutcome.RESERVED;
        } finally {
            lock.unlock();
        }
    }

    public boolean cancelSeat(String participantId) {
        lock.lock();
        try {
            if (participants.remove(participantId)) {
                seats.release();
                return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    public boolean isRegistered(String participantId) {
        lock.lock();
        try {
            return participants.contains(participantId);
        } finally {
            lock.unlock();
        }
    }

    public int getRegisteredCount() {
        lock.lock();
        try {
            return participants.size();
        } finally {
            lock.unlock();
        }
    }

    public int getAvailableSeats() {
        return seats.availablePermits();
    }
}

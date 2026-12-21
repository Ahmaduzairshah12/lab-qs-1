package com.university.conference.session;

/**
 * A conference session with a fixed number of seats.
 *
 * <p>TDD (red): the behaviour is specified by {@code ConferenceSessionTest} and not implemented yet.
 */
public class ConferenceSession {

    private final String id;
    private final String title;
    private final int capacity;

    public ConferenceSession(String id, String title, int capacity) {
        this.id = id;
        this.title = title;
        this.capacity = capacity;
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
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public boolean cancelSeat(String participantId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public boolean isRegistered(String participantId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public int getRegisteredCount() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public int getAvailableSeats() {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}

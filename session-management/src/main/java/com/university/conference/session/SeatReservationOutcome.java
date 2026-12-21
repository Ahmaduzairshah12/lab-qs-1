package com.university.conference.session;

/** Result of trying to reserve a seat in a {@link ConferenceSession}. */
public enum SeatReservationOutcome {
    RESERVED,
    ALREADY_REGISTERED,
    SESSION_FULL
}

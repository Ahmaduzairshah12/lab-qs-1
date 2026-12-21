package com.university.conference.session;

/** Result of trying to reserve a seat in a conference session. */
public enum SeatReservationOutcome {
    RESERVED,
    ALREADY_REGISTERED,
    SESSION_FULL,
    SESSION_NOT_FOUND
}

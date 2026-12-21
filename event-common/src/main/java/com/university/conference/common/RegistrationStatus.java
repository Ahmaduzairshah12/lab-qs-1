package com.university.conference.common;

/** Outcome of processing a {@link RegistrationRequest}. */
public enum RegistrationStatus {
    /** The participant now holds a seat in the session. */
    CONFIRMED,
    /** The participant was already registered for the session. */
    DUPLICATE,
    /** The session has no seats left. */
    SESSION_FULL,
    /** No session exists with the requested id. */
    SESSION_NOT_FOUND;

    public boolean isSuccessful() {
        return this == CONFIRMED;
    }
}

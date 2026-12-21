package com.university.conference.records;

import java.time.Instant;
import java.util.Objects;

import com.university.conference.common.Participant;

/**
 * Permanent record of a confirmed registration.
 *
 * @param recordId     unique, sequential record identifier (for example {@code REG-000001})
 * @param participant  the registered participant
 * @param sessionId    the session they registered for
 * @param registeredAt when the registration was confirmed
 */
public record RegistrationRecord(String recordId, Participant participant, String sessionId, Instant registeredAt) {

    public RegistrationRecord {
        Objects.requireNonNull(recordId, "recordId must not be null");
        Objects.requireNonNull(participant, "participant must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(registeredAt, "registeredAt must not be null");
    }
}

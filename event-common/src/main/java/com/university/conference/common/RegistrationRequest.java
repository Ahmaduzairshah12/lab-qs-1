package com.university.conference.common;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A request from a participant to register for one conference session.
 *
 * @param requestId   unique identifier of this request
 * @param participant the participant asking to register
 * @param sessionId   the session the participant wants to attend
 * @param submittedAt when the request was submitted
 */
public record RegistrationRequest(String requestId, Participant participant, String sessionId, Instant submittedAt) {

    public RegistrationRequest {
        Objects.requireNonNull(requestId, "requestId must not be null");
        Objects.requireNonNull(participant, "participant must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(submittedAt, "submittedAt must not be null");
        if (sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
    }

    /** Creates a request with a random id, submitted now. */
    public static RegistrationRequest of(Participant participant, String sessionId) {
        return new RegistrationRequest(UUID.randomUUID().toString(), participant, sessionId, Instant.now());
    }
}

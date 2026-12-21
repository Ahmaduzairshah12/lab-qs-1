package com.university.conference.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class RegistrationRequestTest {

    private final Participant participant = new Participant("P001", "Ada", "ada@uni.edu");

    @Test
    void factoryAssignsUniqueIdAndTimestamp() {
        RegistrationRequest first = RegistrationRequest.of(participant, "S1");
        RegistrationRequest second = RegistrationRequest.of(participant, "S1");

        assertNotNull(first.submittedAt());
        assertEquals("S1", first.sessionId());
        assertNotEquals(first.requestId(), second.requestId());
    }

    @Test
    void rejectsBlankSessionId() {
        assertThrows(IllegalArgumentException.class, () -> RegistrationRequest.of(participant, " "));
    }

    @Test
    void resultReportsSuccessOnlyWhenConfirmed() {
        RegistrationRequest request = RegistrationRequest.of(participant, "S1");

        assertTrue(RegistrationResult.of(request, RegistrationStatus.CONFIRMED, "ok").isSuccessful());
        assertFalse(RegistrationResult.of(request, RegistrationStatus.DUPLICATE, "dup").isSuccessful());
        assertFalse(RegistrationResult.of(request, RegistrationStatus.SESSION_FULL, "full").isSuccessful());
    }
}

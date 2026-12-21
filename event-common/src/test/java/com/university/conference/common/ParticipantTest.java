package com.university.conference.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ParticipantTest {

    @Test
    @DisplayName("valid participant is created with trimmed fields and lower-case email")
    void createsValidParticipant() {
        Participant participant = new Participant(" P001 ", " Ada Lovelace ", "Ada@Uni.EDU");

        assertEquals("P001", participant.id());
        assertEquals("Ada Lovelace", participant.name());
        assertEquals("ada@uni.edu", participant.email());
    }

    @Test
    @DisplayName("blank id is rejected")
    void rejectsBlankId() {
        assertThrows(IllegalArgumentException.class, () -> new Participant("  ", "Ada", "ada@uni.edu"));
    }

    @Test
    @DisplayName("null name is rejected")
    void rejectsNullName() {
        assertThrows(NullPointerException.class, () -> new Participant("P001", null, "ada@uni.edu"));
    }

    @ParameterizedTest(name = "\"{0}\" is not a valid email")
    @ValueSource(strings = {"ada", "ada@", "@uni.edu", "ada@uni", "ada uni@uni.edu"})
    void rejectsMalformedEmail(String email) {
        assertThrows(IllegalArgumentException.class, () -> new Participant("P001", "Ada", email));
    }
}

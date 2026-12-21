package com.university.conference.records;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.university.conference.common.Participant;

/** Stores registration records. Implementations must be thread-safe. */
public interface RegistrationRecordRepository {

    /** Creates, stores and returns a new record with a freshly assigned record id. */
    RegistrationRecord create(Participant participant, String sessionId, Instant registeredAt);

    Optional<RegistrationRecord> findById(String recordId);

    List<RegistrationRecord> findBySession(String sessionId);

    List<RegistrationRecord> findByParticipant(String participantId);

    /** All records in the order they were created. */
    List<RegistrationRecord> findAll();

    int count();
}

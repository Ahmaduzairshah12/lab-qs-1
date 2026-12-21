package com.university.conference.records;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

import com.university.conference.common.Participant;

/**
 * Thread-safe, in-memory {@link RegistrationRecordRepository}. Record ids come from an
 * {@link AtomicLong}, so concurrent writers always get unique, increasing ids.
 */
public class InMemoryRegistrationRecordRepository implements RegistrationRecordRepository {

    private static final Comparator<RegistrationRecord> CREATION_ORDER =
            Comparator.comparing(RegistrationRecord::recordId);

    private final AtomicLong sequence = new AtomicLong();
    private final ConcurrentMap<String, RegistrationRecord> records = new ConcurrentHashMap<>();

    @Override
    public RegistrationRecord create(Participant participant, String sessionId, Instant registeredAt) {
        String recordId = String.format("REG-%06d", sequence.incrementAndGet());
        RegistrationRecord record = new RegistrationRecord(recordId, participant, sessionId, registeredAt);
        records.put(recordId, record);
        return record;
    }

    @Override
    public Optional<RegistrationRecord> findById(String recordId) {
        return recordId == null ? Optional.empty() : Optional.ofNullable(records.get(recordId));
    }

    @Override
    public List<RegistrationRecord> findBySession(String sessionId) {
        return findMatching(record -> record.sessionId().equals(sessionId));
    }

    @Override
    public List<RegistrationRecord> findByParticipant(String participantId) {
        return findMatching(record -> record.participant().id().equals(participantId));
    }

    @Override
    public List<RegistrationRecord> findAll() {
        return findMatching(record -> true);
    }

    @Override
    public int count() {
        return records.size();
    }

    private List<RegistrationRecord> findMatching(Predicate<RegistrationRecord> filter) {
        return records.values().stream()
                .filter(filter)
                .sorted(CREATION_ORDER)
                .toList();
    }
}

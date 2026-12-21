package com.university.conference.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.university.conference.common.Participant;

class InMemoryRegistrationRecordRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-03-01T09:00:00Z");

    private final Participant ada = new Participant("P1", "Ada", "ada@uni.edu");
    private final Participant alan = new Participant("P2", "Alan", "alan@uni.edu");

    private RegistrationRecordRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRegistrationRecordRepository();
    }

    @Test
    void assignsSequentialRecordIds() {
        RegistrationRecord first = repository.create(ada, "S1", NOW);
        RegistrationRecord second = repository.create(alan, "S1", NOW);

        assertEquals("REG-000001", first.recordId());
        assertEquals("REG-000002", second.recordId());
        assertEquals(first, repository.findById("REG-000001").orElseThrow());
        assertTrue(repository.findById(null).isEmpty());
    }

    @Test
    void findsRecordsBySessionAndParticipant() {
        repository.create(ada, "S1", NOW);
        repository.create(ada, "S2", NOW);
        repository.create(alan, "S1", NOW);

        assertEquals(2, repository.findBySession("S1").size());
        assertEquals(List.of("S1", "S2"),
                repository.findByParticipant("P1").stream().map(RegistrationRecord::sessionId).toList());
        assertEquals(3, repository.count());
        assertEquals(3, repository.findAll().size());
    }

    @Test
    void concurrentWritersGetUniqueIds() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 500; i++) {
            Participant participant = new Participant("P" + i, "Name " + i, "p" + i + "@uni.edu");
            pool.execute(() -> repository.create(participant, "S1", NOW));
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        Set<String> ids = new HashSet<>();
        repository.findAll().forEach(record -> ids.add(record.recordId()));
        assertEquals(500, repository.count());
        assertEquals(500, ids.size());
    }
}

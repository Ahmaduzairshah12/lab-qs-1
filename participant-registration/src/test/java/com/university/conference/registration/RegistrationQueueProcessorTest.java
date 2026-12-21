package com.university.conference.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.university.conference.common.Participant;
import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;
import com.university.conference.records.InMemoryRegistrationRecordRepository;
import com.university.conference.records.RegistrationRecordRepository;
import com.university.conference.session.ConferenceSession;
import com.university.conference.session.InMemorySessionService;
import com.university.conference.session.SessionService;

class RegistrationQueueProcessorTest {

    private SessionService sessions;
    private RegistrationRecordRepository records;
    private RegistrationQueueProcessor queueProcessor;

    @BeforeEach
    void setUp() {
        sessions = new InMemorySessionService();
        records = new InMemoryRegistrationRecordRepository();
        queueProcessor = new RegistrationQueueProcessor(
                new DefaultRegistrationProcessor(sessions, records, Clock.systemUTC()), 16, 4);
    }

    @AfterEach
    void tearDown() {
        queueProcessor.close();
    }

    @Test
    @DisplayName("4 producers x 150 requests: every request is processed and no session is overbooked")
    void producersAndConsumersProcessEveryRequest() throws Exception {
        sessions.createSession("S1", "Cloud", 30);
        sessions.createSession("S2", "Security", 20);
        sessions.createSession("S3", "AI", 10);
        List<String> sessionIds = List.of("S1", "S2", "S3");
        ConcurrentLinkedQueue<CompletableFuture<RegistrationResult>> futures = new ConcurrentLinkedQueue<>();

        ExecutorService producers = Executors.newFixedThreadPool(4);
        for (int producer = 0; producer < 4; producer++) {
            int offset = producer * 150;
            producers.execute(() -> {
                for (int i = 0; i < 150; i++) {
                    Participant participant = participant(offset + i);
                    String sessionId = sessionIds.get(i % sessionIds.size());
                    try {
                        futures.add(queueProcessor.submit(RegistrationRequest.of(participant, sessionId)));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            });
        }
        producers.shutdown();
        assertTrue(producers.awaitTermination(10, TimeUnit.SECONDS));

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).get(10, TimeUnit.SECONDS);

        assertEquals(600, futures.size());
        assertEquals(600, queueProcessor.getProcessedCount());
        long confirmed = futures.stream().map(CompletableFuture::join).filter(RegistrationResult::isSuccessful).count();
        assertEquals(60, confirmed);
        for (ConferenceSession session : sessions.listSessions()) {
            assertEquals(session.getCapacity(), session.getRegisteredCount(), session.getId());
            assertEquals(session.getCapacity(), records.findBySession(session.getId()).size(), session.getId());
        }
    }

    @Test
    @DisplayName("duplicate requests racing through the queue are confirmed only once")
    void duplicatesInQueueConfirmedOnce() throws Exception {
        sessions.createSession("S1", "Cloud", 10);
        Participant ada = participant(1);

        List<CompletableFuture<RegistrationResult>> futures = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            futures.add(queueProcessor.submit(RegistrationRequest.of(ada, "S1")));
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).get(5, TimeUnit.SECONDS);

        Map<RegistrationStatus, Long> byStatus = futures.stream()
                .map(CompletableFuture::join)
                .collect(Collectors.groupingBy(RegistrationResult::status, Collectors.counting()));
        assertEquals(Map.of(RegistrationStatus.CONFIRMED, 1L, RegistrationStatus.DUPLICATE, 19L), byStatus);
        assertEquals(1, records.count());
    }

    @Test
    @DisplayName("requests are processed by the consumer worker threads")
    void processedByWorkerThreads() throws Exception {
        sessions.createSession("S1", "Cloud", 10);

        RegistrationResult result = queueProcessor.submit(RegistrationRequest.of(participant(1), "S1"))
                .get(5, TimeUnit.SECONDS);

        assertTrue(result.processedBy().startsWith("registration-worker-"), result.processedBy());
    }

    @Test
    @DisplayName("a processing failure completes the future exceptionally without killing the worker")
    void failureIsReportedThroughFuture() throws Exception {
        RegistrationQueueProcessor failing = new RegistrationQueueProcessor(request -> {
            throw new IllegalStateException("boom");
        }, 4, 1);
        try {
            CompletableFuture<RegistrationResult> first = failing.submit(RegistrationRequest.of(participant(1), "S1"));
            CompletableFuture<RegistrationResult> second = failing.submit(RegistrationRequest.of(participant(2), "S1"));

            ExecutionException error = assertThrows(ExecutionException.class, () -> first.get(5, TimeUnit.SECONDS));
            assertTrue(error.getCause() instanceof IllegalStateException);
            assertThrows(ExecutionException.class, () -> second.get(5, TimeUnit.SECONDS));
        } finally {
            failing.close();
        }
    }

    @Test
    @DisplayName("submitting after close is rejected")
    void rejectsSubmitAfterClose() {
        queueProcessor.close();

        assertThrows(IllegalStateException.class,
                () -> queueProcessor.submit(RegistrationRequest.of(participant(1), "S1")));
    }

    @Test
    void rejectsInvalidConfiguration() {
        RegistrationProcessor noop = request -> null;
        assertThrows(IllegalArgumentException.class, () -> new RegistrationQueueProcessor(noop, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new RegistrationQueueProcessor(noop, 1, 0));
    }

    private static Participant participant(int i) {
        return new Participant("P" + i, "Participant " + i, "p" + i + "@uni.edu");
    }
}

package com.university.conference.registration;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.university.conference.common.Participant;
import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;

/**
 * Asynchronous front end: each request runs on a fixed thread pool and the caller gets a
 * {@link CompletableFuture} straight away instead of waiting.
 */
public class AsyncRegistrationService implements AutoCloseable {

    private final RegistrationProcessor processor;
    private final ExecutorService executor;

    public AsyncRegistrationService(RegistrationProcessor processor, int threads) {
        this.processor = Objects.requireNonNull(processor, "processor must not be null");
        if (threads <= 0) {
            throw new IllegalArgumentException("threads must be positive but was " + threads);
        }
        this.executor = Executors.newFixedThreadPool(threads, new NamedThreadFactory("async-registration"));
    }

    /** Processes one request on the pool. */
    public CompletableFuture<RegistrationResult> registerAsync(RegistrationRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        return CompletableFuture.supplyAsync(() -> processor.process(request), executor);
    }

    /** Processes all requests in parallel; completes when every one has finished, keeping input order. */
    public CompletableFuture<List<RegistrationResult>> registerAllAsync(List<RegistrationRequest> requests) {
        List<CompletableFuture<RegistrationResult>> futures = requests.stream()
                .map(this::registerAsync)
                .toList();
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .thenApply(ignored -> futures.stream().map(CompletableFuture::join).toList());
    }

    /** Registers one participant for several sessions at once. */
    public CompletableFuture<List<RegistrationResult>> registerForSessionsAsync(Participant participant,
                                                                                List<String> sessionIds) {
        List<RegistrationRequest> requests = sessionIds.stream()
                .map(sessionId -> RegistrationRequest.of(participant, sessionId))
                .toList();
        return registerAllAsync(requests);
    }

    /** Stops accepting work and waits up to 30 seconds for running requests to finish. */
    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}

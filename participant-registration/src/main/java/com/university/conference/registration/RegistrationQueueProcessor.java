package com.university.conference.registration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;

/**
 * Producer-consumer pipeline for registration requests.
 *
 * <ul>
 *   <li><b>Producers</b> (any number of caller threads) call {@link #submit}, which puts the request on a
 *       bounded {@link BlockingQueue}. When the queue is full, {@code submit} blocks: this back-pressure
 *       stops a registration rush from exhausting memory.</li>
 *   <li><b>Consumers</b> are a fixed pool of worker threads that take requests off the queue and hand
 *       them to the {@link RegistrationProcessor}.</li>
 * </ul>
 *
 * <p>Each submission returns a {@link CompletableFuture} that the consumer completes with the result.
 * {@link #close()} sends one "poison pill" per consumer so workers finish the queued work and stop.
 */
public class RegistrationQueueProcessor implements AutoCloseable {

    private static final PendingRegistration POISON_PILL = new PendingRegistration(null, null);

    private final RegistrationProcessor processor;
    private final BlockingQueue<PendingRegistration> queue;
    private final ExecutorService consumers;
    private final int consumerCount;
    private final AtomicBoolean accepting = new AtomicBoolean(true);
    private final AtomicLong processedCount = new AtomicLong();

    public RegistrationQueueProcessor(RegistrationProcessor processor, int queueCapacity, int consumerCount) {
        this.processor = Objects.requireNonNull(processor, "processor must not be null");
        if (queueCapacity <= 0 || consumerCount <= 0) {
            throw new IllegalArgumentException("queueCapacity and consumerCount must be positive");
        }
        this.queue = new ArrayBlockingQueue<>(queueCapacity);
        this.consumerCount = consumerCount;
        this.consumers = Executors.newFixedThreadPool(consumerCount, new NamedThreadFactory("registration-worker"));
        for (int i = 0; i < consumerCount; i++) {
            consumers.execute(this::consumeUntilPoisoned);
        }
    }

    /**
     * Producer side: queues a request, blocking while the queue is full.
     *
     * @throws IllegalStateException if the processor has been closed
     * @throws InterruptedException  if the producer is interrupted while waiting for queue space
     */
    public CompletableFuture<RegistrationResult> submit(RegistrationRequest request) throws InterruptedException {
        Objects.requireNonNull(request, "request must not be null");
        if (!accepting.get()) {
            throw new IllegalStateException("Registration queue is closed");
        }
        CompletableFuture<RegistrationResult> result = new CompletableFuture<>();
        queue.put(new PendingRegistration(request, result));
        return result;
    }

    /** Number of requests the consumers have finished processing. */
    public long getProcessedCount() {
        return processedCount.get();
    }

    /** Number of requests waiting in the queue. */
    public int getQueuedCount() {
        return queue.size();
    }

    private void consumeUntilPoisoned() {
        try {
            while (true) {
                PendingRegistration pending = queue.take();
                if (pending == POISON_PILL) {
                    return;
                }
                handle(pending);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // A worker must survive any failure in one request and report it through that request's future,
    // otherwise the caller would wait forever and the pool would lose a consumer.
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    private void handle(PendingRegistration pending) {
        try {
            pending.result().complete(processor.process(pending.request()));
        } catch (RuntimeException e) {
            pending.result().completeExceptionally(e);
        } finally {
            processedCount.incrementAndGet();
        }
    }

    /**
     * Stops accepting requests, lets consumers drain the queue, then stops them. Any request that
     * slipped in after the poison pills is failed rather than left hanging.
     */
    @Override
    public void close() {
        if (!accepting.compareAndSet(true, false)) {
            return;
        }
        try {
            for (int i = 0; i < consumerCount; i++) {
                queue.put(POISON_PILL);
            }
            consumers.shutdown();
            if (!consumers.awaitTermination(30, TimeUnit.SECONDS)) {
                consumers.shutdownNow();
            }
        } catch (InterruptedException e) {
            consumers.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            failLeftovers();
        }
    }

    private void failLeftovers() {
        List<PendingRegistration> leftovers = new ArrayList<>();
        queue.drainTo(leftovers);
        for (PendingRegistration pending : leftovers) {
            if (pending != POISON_PILL) {
                pending.result().completeExceptionally(new IllegalStateException("Registration queue was closed"));
            }
        }
    }

    private record PendingRegistration(RegistrationRequest request, CompletableFuture<RegistrationResult> result) {
    }
}

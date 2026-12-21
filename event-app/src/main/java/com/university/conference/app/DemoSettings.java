package com.university.conference.app;

/**
 * Tunable parameters for the concurrent registration demo.
 *
 * @param participants      number of participants rushing to register
 * @param producerThreads   threads submitting requests into the queue (producers)
 * @param workerThreads     threads processing requests from the queue (consumers)
 * @param queueCapacity     size of the bounded request queue
 * @param latencyMillis     simulated processing time per request
 * @param duplicateEveryNth every n-th participant re-submits one request, to exercise duplicate detection
 * @param randomSeed        seed so the generated requests are the same on every run
 */
public record DemoSettings(int participants, int producerThreads, int workerThreads, int queueCapacity,
                           long latencyMillis, int duplicateEveryNth, long randomSeed) {

    public static DemoSettings defaults() {
        return new DemoSettings(120, 4, 8, 32, 5, 10, 42L);
    }
}

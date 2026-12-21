package com.university.conference.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import com.university.conference.common.Participant;
import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;
import com.university.conference.registration.NamedThreadFactory;
import com.university.conference.registration.RegistrationProcessor;
import com.university.conference.registration.RegistrationQueueProcessor;
import com.university.conference.session.ConferenceSession;
import com.university.conference.session.SessionService;

/**
 * Simulates registration opening: many participants submit requests at the same moment from several
 * producer threads, a pool of consumer threads processes them from a bounded queue, and the session
 * capacities hold.
 */
public class ConcurrentRegistrationDemo {

    private final SessionService sessionService;
    private final RegistrationProcessor processor;
    private final DemoSettings settings;

    public ConcurrentRegistrationDemo(SessionService sessionService, RegistrationProcessor processor,
                                      DemoSettings settings) {
        this.sessionService = sessionService;
        this.processor = processor;
        this.settings = settings;
    }

    /**
     * Runs the demo.
     *
     * @param onResult called for each result as soon as it completes (on the worker thread)
     */
    public DemoReport run(Consumer<RegistrationResult> onResult) throws InterruptedException {
        List<RegistrationRequest> requests = generateRequests();
        List<CompletableFuture<RegistrationResult>> futures = Collections.synchronizedList(new ArrayList<>());
        Set<String> workerThreads = ConcurrentHashMap.newKeySet();

        long start = System.nanoTime();
        try (RegistrationQueueProcessor queue = new RegistrationQueueProcessor(
                processor, settings.queueCapacity(), settings.workerThreads())) {
            produce(requests, queue, futures, onResult, workerThreads);
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        }
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        List<RegistrationResult> results = futures.stream().map(CompletableFuture::join).toList();
        return new DemoReport(results, countByStatus(results), seatsTaken(), capacities(),
                workerThreads.size(), elapsedMillis);
    }

    private void produce(List<RegistrationRequest> requests, RegistrationQueueProcessor queue,
                         List<CompletableFuture<RegistrationResult>> futures,
                         Consumer<RegistrationResult> onResult, Set<String> workerThreads)
            throws InterruptedException {
        int producers = settings.producerThreads();
        ExecutorService producerPool = Executors.newFixedThreadPool(producers, new NamedThreadFactory("producer"));
        for (int p = 0; p < producers; p++) {
            List<RegistrationRequest> share = everyNth(requests, p, producers);
            producerPool.execute(() -> {
                for (RegistrationRequest request : share) {
                    try {
                        futures.add(queue.submit(request).whenComplete((result, error) -> {
                            if (result != null) {
                                workerThreads.add(result.processedBy());
                                onResult.accept(result);
                            }
                        }));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            });
        }
        producerPool.shutdown();
        if (!producerPool.awaitTermination(1, TimeUnit.MINUTES)) {
            producerPool.shutdownNow();
        }
    }

    /** Each participant asks for 1-3 random sessions; every n-th participant also re-submits a duplicate. */
    private List<RegistrationRequest> generateRequests() {
        Random random = new Random(settings.randomSeed());
        List<String> sessionIds = sessionService.listSessions().stream().map(ConferenceSession::getId).toList();
        List<RegistrationRequest> requests = new ArrayList<>();
        for (int i = 1; i <= settings.participants(); i++) {
            Participant participant = new Participant(
                    String.format("P%03d", i), "Participant " + i, "participant" + i + "@uni.edu");
            List<String> shuffled = new ArrayList<>(sessionIds);
            Collections.shuffle(shuffled, random);
            List<String> wanted = shuffled.subList(0, 1 + random.nextInt(Math.min(3, shuffled.size())));
            wanted.forEach(sessionId -> requests.add(RegistrationRequest.of(participant, sessionId)));
            if (i % settings.duplicateEveryNth() == 0) {
                requests.add(RegistrationRequest.of(participant, wanted.get(0)));
            }
        }
        Collections.shuffle(requests, random);
        return requests;
    }

    private static <T> List<T> everyNth(List<T> items, int offset, int step) {
        List<T> share = new ArrayList<>();
        for (int i = offset; i < items.size(); i += step) {
            share.add(items.get(i));
        }
        return share;
    }

    /** Counts results per status, listing every status (zero included) in declaration order. */
    private static Map<RegistrationStatus, Long> countByStatus(List<RegistrationResult> results) {
        return Arrays.stream(RegistrationStatus.values())
                .collect(Collectors.toMap(Function.identity(),
                        status -> results.stream().filter(result -> result.status() == status).count(),
                        Long::sum,
                        () -> new EnumMap<>(RegistrationStatus.class)));
    }

    private Map<String, Integer> seatsTaken() {
        return sessionProperty(ConferenceSession::getRegisteredCount);
    }

    private Map<String, Integer> capacities() {
        return sessionProperty(ConferenceSession::getCapacity);
    }

    /** Builds an unmodifiable, id-ordered map of one property per session. */
    private Map<String, Integer> sessionProperty(ToIntFunction<ConferenceSession> property) {
        return Collections.unmodifiableMap(sessionService.listSessions().stream()
                .collect(Collectors.toMap(ConferenceSession::getId, property::applyAsInt,
                        Integer::sum, LinkedHashMap::new)));
    }
}

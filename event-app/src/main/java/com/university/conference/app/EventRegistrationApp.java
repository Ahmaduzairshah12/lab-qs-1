package com.university.conference.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.university.conference.common.Participant;
import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;
import com.university.conference.records.InMemoryRegistrationRecordRepository;
import com.university.conference.records.RegistrationRecordRepository;
import com.university.conference.records.RegistrationReportGenerator;
import com.university.conference.registration.AsyncRegistrationService;
import com.university.conference.registration.DefaultRegistrationProcessor;
import com.university.conference.registration.RegistrationProcessor;
import com.university.conference.session.InMemorySessionService;
import com.university.conference.session.SessionService;

/**
 * Command-line entry point. Wires the modules together (composition root) and runs the concurrent
 * registration demonstration.
 *
 * <p>Usage: {@code java -jar event-registration-app.jar [output.csv]}
 */
public final class EventRegistrationApp {

    private static final int LIVE_LOG_LINES = 20;

    private final PrintStream out;

    EventRegistrationApp(PrintStream out) {
        this.out = out;
    }

    public static void main(String[] args) throws InterruptedException, IOException {
        Path csvPath = Path.of(args.length > 0 ? args[0] : "registration-records.csv");
        new EventRegistrationApp(System.out).run(DemoSettings.defaults(), csvPath);
    }

    void run(DemoSettings settings, Path csvPath) throws InterruptedException, IOException {
        SessionService sessions = new InMemorySessionService();
        sessions.createSession("KEYNOTE", "Opening Keynote: The Future of Computing", 100);
        sessions.createSession("AI-WORKSHOP", "Hands-on Applied AI Workshop", 25);
        sessions.createSession("CLOUD-LAB", "Cloud-Native Lab", 20);
        sessions.createSession("CYBER-SEC", "Cyber Security CTF", 15);

        RegistrationRecordRepository records = new InMemoryRegistrationRecordRepository();
        RegistrationProcessor core = new DefaultRegistrationProcessor(sessions, records, Clock.systemUTC());
        RegistrationProcessor processor = new SimulatedLatencyProcessor(core, settings.latencyMillis());

        printBanner(settings);
        DemoReport report = new ConcurrentRegistrationDemo(sessions, processor, settings).run(liveLogger());
        printSummary(report, settings);

        demonstrateCompletableFuture(core);

        RegistrationReportGenerator reports = new RegistrationReportGenerator();
        Files.writeString(csvPath, reports.toCsv(records.findAll()), StandardCharsets.UTF_8);
        out.printf("%nRegistration records: %d written to %s%n", records.count(), csvPath.toAbsolutePath());
        out.println("Records per session: " + reports.countBySession(records.findAll()));
    }

    private java.util.function.Consumer<RegistrationResult> liveLogger() {
        AtomicInteger printed = new AtomicInteger();
        return result -> {
            int n = printed.incrementAndGet();
            if (n <= LIVE_LOG_LINES) {
                out.printf("  [%-21s] %-4s -> %-11s : %s%n", result.processedBy(),
                        result.request().participant().id(), result.request().sessionId(), result.status());
            } else if (n == LIVE_LOG_LINES + 1) {
                out.println("  ... (remaining results processed concurrently, summarised below)");
            }
        };
    }

    private void printBanner(DemoSettings s) {
        out.println("=== University Tech Conference: concurrent registration demo ===");
        out.printf("Producer-consumer: %d producer threads -> bounded queue (%d) -> %d worker threads%n",
                s.producerThreads(), s.queueCapacity(), s.workerThreads());
        out.printf("%d participants, simulated processing time %d ms per request%n%n",
                s.participants(), s.latencyMillis());
        out.println("Live results (worker thread, participant, session, outcome):");
    }

    private void printSummary(DemoReport report, DemoSettings settings) {
        int total = report.results().size();
        out.printf("%nProcessed %d requests in %d ms on %d worker threads "
                        + "(about %d ms if processed one at a time)%n",
                total, report.elapsedMillis(), report.workerThreadsUsed(), total * settings.latencyMillis());

        out.println("\nOutcome counts:");
        for (Map.Entry<RegistrationStatus, Long> entry : report.statusCounts().entrySet()) {
            out.printf("  %-18s %4d%n", entry.getKey(), entry.getValue());
        }

        out.println("\nSession capacity check:");
        out.printf("  %-12s %8s %8s%n", "SESSION", "TAKEN", "CAPACITY");
        report.seatsTaken().forEach((id, taken) ->
                out.printf("  %-12s %8d %8d%n", id, taken, report.capacities().get(id)));
        out.println(report.capacityRespected()
                ? "  OK: no session exceeded its capacity."
                : "  ERROR: a session exceeded its capacity!");
    }

    /** A late participant registers for three sessions at once using CompletableFuture composition. */
    private void demonstrateCompletableFuture(RegistrationProcessor processor) throws InterruptedException {
        out.println("\nCompletableFuture demo: late participant registers for 3 sessions in parallel");
        Participant late = new Participant("P999", "Late Registrant", "late@uni.edu");
        try (AsyncRegistrationService async = new AsyncRegistrationService(processor, 3)) {
            List<RegistrationResult> results = async
                    .registerForSessionsAsync(late, List.of("KEYNOTE", "CLOUD-LAB", "CYBER-SEC"))
                    .orTimeout(10, TimeUnit.SECONDS)
                    .join();
            results.forEach(r -> out.printf("  [%-21s] %-11s : %-12s %s%n",
                    r.processedBy(), r.request().sessionId(), r.status(), r.message()));
        }
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Interrupted during CompletableFuture demo");
        }
    }
}

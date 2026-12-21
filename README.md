# Event Registration System

![CI](../../actions/workflows/ci.yml/badge.svg)

A small-scale, concurrent event registration system for a university technical conference.
Registration opens for everyone at once, so the system has to handle many simultaneous requests
while never letting a session go over its capacity and never registering the same person twice.

Built with **Java 17** and **Maven**, tested with **JUnit 5**, checked with **PMD**, **JaCoCo** and
**SonarCloud**, and built automatically by **GitHub Actions**.

---

## 1. Architecture

The system is a multi-module Maven project. Each module has one responsibility (high cohesion), and
modules talk to each other only through interfaces (low coupling).

```mermaid
graph TD
    APP[event-app<br/>composition root + demo] --> REG
    APP --> SES
    APP --> REC
    REG[participant-registration<br/>processes requests<br/>async + producer-consumer] --> SES
    REG --> REC
    SES[session-management<br/>sessions + seat capacity] --> COM
    REC[registration-records<br/>record storage + reports] --> COM
    REG --> COM
    COM[event-common<br/>shared domain types]
```

| Module | Responsibility | Key types |
|---|---|---|
| `event-common` | Shared, immutable domain model | `Participant`, `RegistrationRequest`, `RegistrationResult`, `RegistrationStatus` |
| `session-management` | Sessions and thread-safe capacity control | `SessionService` (interface), `InMemorySessionService`, `ConferenceSession` |
| `registration-records` | Storing confirmed registrations, CSV reports | `RegistrationRecordRepository` (interface), `InMemoryRegistrationRecordRepository`, `RegistrationReportGenerator` |
| `participant-registration` | Processing registration requests, concurrently and asynchronously | `RegistrationProcessor` (interface), `DefaultRegistrationProcessor`, `AsyncRegistrationService`, `RegistrationQueueProcessor` |
| `event-app` | Wires the modules together; runnable demo | `EventRegistrationApp`, `ConcurrentRegistrationDemo` |

How modularity is kept:

- `session-management` and `registration-records` do not know about each other or about registration.
- `DefaultRegistrationProcessor` depends only on the `SessionService` and `RegistrationRecordRepository`
  **interfaces**; the concrete in-memory classes are chosen in one place, `EventRegistrationApp`.
- Domain objects are immutable Java `record`s, validated in their constructors.
- Time is injected as a `java.time.Clock`, so tests are deterministic.

## 2. Concurrency and asynchronous processing

| Requirement | Where | How |
|---|---|---|
| Executor service / thread pool | `AsyncRegistrationService`, `RegistrationQueueProcessor` | Fixed thread pools (`Executors.newFixedThreadPool`) with named threads (`NamedThreadFactory`) |
| `CompletableFuture` | `AsyncRegistrationService` | `supplyAsync` per request; `allOf` + `thenApply` to combine a batch, e.g. one participant registering for several sessions in parallel |
| Producer-consumer | `RegistrationQueueProcessor` | Producers `put` requests on a bounded `ArrayBlockingQueue` (blocks when full: back-pressure); consumer threads `take` and process them; poison pills shut the consumers down cleanly. Each submission returns a `CompletableFuture` completed by the consumer. |
| Locks and semaphores | `ConferenceSession` | A fair `Semaphore` holds one permit per seat. A per-session `ReentrantLock` makes "check duplicate, take permit, add participant" one atomic step, so no session is ever overbooked or double-booked. |
| Thread-safe storage | `InMemorySessionService`, `InMemoryRegistrationRecordRepository` | `ConcurrentHashMap`, `AtomicLong` record ids |

## 3. Build and run

Requires JDK 17+ and Maven 3.9+.

```bash
mvn clean verify          # compile, run all tests, package jars, coverage report, PMD gate
java -jar event-app/target/event-registration-app.jar            # run the concurrent demo
java -jar event-app/target/event-registration-app.jar out.csv    # choose where records are written
```

| Maven phase | What happens |
|---|---|
| `compile` | Compiles all modules with `-Xlint:all` |
| `test` | Runs 47 JUnit 5 tests (Surefire) with JaCoCo instrumentation |
| `package` | Builds a jar per module and an executable fat jar `event-registration-app.jar` (Shade plugin) |
| `verify` | Writes JaCoCo coverage reports (`*/target/site/jacoco/index.html`) and fails the build on any PMD violation |

### Demo output (shortened)

The demo opens registration for 120 participants at once: 4 producer threads push about 250 requests,
including deliberate duplicates, through a bounded queue to 8 worker threads.

```text
Live results (worker thread, participant, session, outcome):
  [registration-worker-4] P083 -> AI-WORKSHOP : CONFIRMED
  [registration-worker-2] P061 -> CYBER-SEC   : CONFIRMED
  ...
Processed 254 requests in 198 ms on 8 worker threads (about 1270 ms if processed one at a time)

Outcome counts:
  CONFIRMED           127
  DUPLICATE            10
  SESSION_FULL        117

Session capacity check:
  SESSION         TAKEN CAPACITY
  AI-WORKSHOP        25       25
  CLOUD-LAB          20       20
  CYBER-SEC          15       15
  KEYNOTE            67      100
  OK: no session exceeded its capacity.
```

Full output: [docs/concurrency-demo-output.txt](docs/concurrency-demo-output.txt).

## 4. Testing, TDD and code quality

**47 JUnit 5 tests, all passing.** Full run: [docs/test-results.txt](docs/test-results.txt).

| Required test | Test |
|---|---|
| Valid registration | `DefaultRegistrationProcessorTest.validRegistrationIsConfirmedAndRecorded`, `ConferenceSessionTest.reservesSeatForNewParticipant` |
| Duplicate registration | `DefaultRegistrationProcessorTest.duplicateRegistrationIsRejected`, `ConferenceSessionTest.rejectsDuplicateReservation`, `RegistrationQueueProcessorTest.duplicatesInQueueConfirmedOnce` |
| Session capacity limit | `DefaultRegistrationProcessorTest.registrationRejectedWhenSessionFull`, `ConferenceSessionTest.rejectsReservationWhenFull` |
| Capacity under concurrency | `ConferenceSessionTest.neverExceedsCapacityUnderContention` (200 threads, 20 seats), `AsyncRegistrationServiceTest.concurrentRegistrationsRespectCapacity`, `RegistrationQueueProcessorTest.producersAndConsumersProcessEveryRequest` |

- **TDD (red, green, refactor):** seat reservation in `ConferenceSession` was built test-first, with one
  commit per step and the test output of each step saved. See [docs/tdd/README.md](docs/tdd/README.md).
- **Code quality:** PMD found 36 issues; each was fixed or excluded with a written reason, and PMD now
  runs as a build gate. Line coverage is 85–100% per module. See [docs/code-quality.md](docs/code-quality.md).

## 5. CI/CD with GitHub Actions

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every push to any branch and on pull
requests to `main` and `develop`:

1. **Build, test & quality gate:** `mvn verify` on JDK 17. Publishes a JUnit results table on the run
   page and uploads the test, coverage and PMD reports and the jar.
2. **Concurrent registration demo:** runs the packaged jar and fails if any session is overbooked.
3. **SonarCloud analysis:** runs once SonarCloud is configured (below) and is skipped until then.

### Enabling SonarCloud (optional)

1. Sign in at <https://sonarcloud.io> with GitHub and import this repository.
2. Under the project's *Administration > Analysis Method*, turn **off** Automatic Analysis.
3. In the GitHub repository, go to *Settings > Secrets and variables > Actions* and add:
   - secret `SONAR_TOKEN`: a token generated in SonarCloud
   - variables `SONAR_ORGANIZATION` and `SONAR_PROJECT_KEY`: shown on the SonarCloud project page
4. Push a commit. The *SonarCloud analysis* job will upload results, including JaCoCo coverage.

## 6. Version control workflow

Development followed a feature-branch workflow:

- `main` holds released code; `develop` is the integration branch.
- Each feature was built on its own `feature/*` branch and merged into `develop` with `--no-ff`, so
  the merge commits show what each branch delivered:
  `feature/domain-model`, `feature/session-management`, `feature/registration-records`,
  `feature/participant-registration`, `feature/demo-app`, `feature/ci-quality`, `feature/docs`.
- `develop` was merged into `main` for release `v1.0.0`.
- Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/)
  (`feat:`, `test:`, `refactor:`, `fix:`, `build:`, `ci:`, `docs:`) and explain *why*, not just *what*.

```bash
git log --oneline --graph --all    # view the branch and merge history
```

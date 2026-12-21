# Code quality

Three tools work together:

| Tool | Purpose | Where it runs |
|---|---|---|
| **PMD 7** (`maven-pmd-plugin`) | Static analysis: bug patterns, concurrency pitfalls, design smells | Every `mvn verify`, locally and in CI. The build **fails** on any violation. |
| **JaCoCo** | Test coverage | Every `mvn verify`; HTML report in `*/target/site/jacoco/index.html` |
| **SonarCloud** (SonarQube as a service) | Dashboard of bugs, code smells, duplication and coverage | CI job `sonar`, once the project is connected (see README section 5) |

## Issues found and how they were addressed

The project was first analysed with PMD's full `bestpractices`, `errorprone`, `multithreading`,
`performance` and `design` rule categories. That reported **36 violations**; the full list is in
[quality/pmd-before.txt](quality/pmd-before.txt).

| # | Rule (count) | Location | Problem | Action |
|---|---|---|---|---|
| 1 | `AvoidCatchingGenericException` (1) | `DefaultRegistrationProcessor.confirm` | Caught every `RuntimeException` to release the seat when saving the record failed. A catch-all can hide unrelated bugs, and it missed `Error`s, which would leak a seat. | **Fixed.** Rewritten with `try`/`finally`: the seat is released whenever no record was created, whatever the cause. Covered by `releasesSeatWhenRecordingFails`. |
| 2 | `SignatureDeclareThrowsException` (1) | `EventRegistrationApp.main` | `throws Exception` hides which failures can actually happen. | **Fixed.** Declares `InterruptedException, IOException`. |
| 3 | `UseConcurrentHashMap` (3) | `ConcurrentRegistrationDemo` | Result maps were built by filling mutable `HashMap`/`EnumMap` objects in a class full of threads. They were not actually shared, but the code made that hard to see. | **Fixed.** Built with `Collectors.toMap` and returned unmodifiable, so they cannot be mutated by another thread. |
| 4 | `AvoidCatchingGenericException` (1) | `RegistrationQueueProcessor.handle` | Worker thread catches `RuntimeException`. | **Kept on purpose, documented and suppressed.** If one request throws, the worker must report it through that request's `CompletableFuture` and keep running; otherwise the caller waits forever and the pool loses a consumer. Covered by `failureIsReportedThroughFuture`. |
| 5 | `DoNotUseThreads` (27) | Concurrency classes | J2EE rule: web apps inside a Java EE container must not manage threads. | **Rule excluded.** This is a standalone application whose purpose is managed concurrency (executors, `CompletableFuture`, producer-consumer); the rule does not apply. |
| 6 | `AvoidInstantiatingObjectsInLoops` (3) | Demo request generator, queue shutdown | Objects created inside loops. | **Rule excluded.** Creating one request or participant per iteration is the intended behaviour, and the scale is small. |

**Result:** 0 PMD violations. The rule set, with the two exclusions and their reasons, is in
[`config/pmd/ruleset.xml`](../config/pmd/ruleset.xml) and enforced on every build, so new issues fail CI.

The compiler runs with `-Xlint:all`. It flagged one more issue, fixed during development:
`RegistrationQueueProcessor.close()` declared `throws InterruptedException`, which `AutoCloseable`
code should not do. It now restores the thread's interrupt flag instead.

## Test coverage (JaCoCo)

| Module | Line coverage | Branch coverage |
|---|---:|---:|
| event-common | 100% | 100% |
| session-management | 94.9% | 92.9% |
| registration-records | 100% | 80% |
| participant-registration | 85.6% | 83.3% |
| event-app | 91.1% | 75% |

## Clean-code practices applied

- **Single responsibility:** one module per concern; small classes with one job each.
- **Depend on abstractions:** `SessionService`, `RegistrationRecordRepository` and `RegistrationProcessor`
  are interfaces; implementations are chosen only in `EventRegistrationApp`.
- **Immutability:** domain types are validated `record`s.
- **Decorator instead of flags:** `SimulatedLatencyProcessor` adds the demo's delay without touching
  the real processor.
- **No duplicated locking code:** `ConferenceSession.withLock`.
- **Testability:** injected `Clock`; thread pools are closed with try-with-resources.
- **Meaningful names:** for example `reserveSeat`, `SeatReservationOutcome.SESSION_FULL`, and thread
  names `registration-worker-3`.

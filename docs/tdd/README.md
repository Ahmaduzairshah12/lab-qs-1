# TDD: red, green, refactor for seat reservation

**Feature:** reserving a seat in a conference session, with duplicate detection and a capacity limit
that holds under concurrent access (`session-management` module, `ConferenceSession`).

Each step is its own commit on `feature/session-management`, and the Maven test output of each step
is saved next to this file.

| Step | Commit message | Test result | Evidence |
|---|---|---|---|
| Red | `test(session): add failing tests for seat reservation (TDD red)` | 7 run, **1 failure, 6 errors** | [01-red-test-run.txt](01-red-test-run.txt) |
| Green | `feat(session): implement seat reservation with lock and semaphore (TDD green)` | 7 run, **0 failures** | [02-green-test-run.txt](02-green-test-run.txt) |
| Refactor | `refactor(session): extract lock helper and validate session fields (TDD refactor)` | 7 run, **0 failures** | [03-refactor-test-run.txt](03-refactor-test-run.txt) |

To see the exact code of each step:

```bash
git log --oneline --grep="TDD"
git show <commit-id>
```

## 1. Red: write the tests first

`ConferenceSessionTest` specifies the behaviour before any of it exists:

- a valid registration reserves a seat
- a duplicate registration is rejected and does not use a seat
- registration is rejected once capacity is reached
- cancelling frees the seat
- capacity must be positive
- 200 concurrent registrations never exceed a capacity of 20
- the same participant racing on 50 threads is registered exactly once

`ConferenceSession` was only a compiling skeleton whose methods threw `UnsupportedOperationException`,
so all 7 tests failed for the right reason (missing behaviour, not a compile error):

```text
[ERROR] Tests run: 7, Failures: 1, Errors: 6, Skipped: 0
[ERROR]   ConferenceSessionTest$SingleThreaded.rejectsNonPositiveCapacity:75 Expected java.lang.IllegalArgumentException to be thrown, but nothing was thrown.
[ERROR]   ConferenceSessionTest$SingleThreaded.reservesSeatForNewParticipant:33 UnsupportedOperation Not implemented yet
...
```

## 2. Green: simplest code that passes

The first implementation used a fair `Semaphore` (one permit per seat) and a `ReentrantLock` around
"check for a duplicate, try to take a permit, add the participant". Each method repeated its own
`lock()` / `try` / `finally unlock()` block. Simple and correct: all 7 tests pass.

## 3. Refactor: improve the design, behaviour unchanged

- Replaced four copies of the lock/try/finally pattern with one `withLock(Supplier)` helper.
- Added validation of the session id and title, and a clearer capacity error message.
- Renamed `participants` to `participantIds` and documented the locking strategy in Javadoc.
- Added `toString()` for readable logs.

The same 7 tests still pass, which shows the refactor did not change behaviour.

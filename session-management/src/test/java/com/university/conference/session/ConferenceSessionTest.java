package com.university.conference.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ConferenceSessionTest {

    @Nested
    @DisplayName("single-threaded behaviour")
    class SingleThreaded {

        @Test
        @DisplayName("valid registration reserves a seat")
        void reservesSeatForNewParticipant() {
            ConferenceSession session = new ConferenceSession("S1", "Cloud Computing", 2);

            assertEquals(SeatReservationOutcome.RESERVED, session.reserveSeat("P1"));
            assertTrue(session.isRegistered("P1"));
            assertEquals(1, session.getRegisteredCount());
            assertEquals(1, session.getAvailableSeats());
        }

        @Test
        @DisplayName("duplicate registration is rejected and does not use a seat")
        void rejectsDuplicateReservation() {
            ConferenceSession session = new ConferenceSession("S1", "Cloud Computing", 2);
            session.reserveSeat("P1");

            assertEquals(SeatReservationOutcome.ALREADY_REGISTERED, session.reserveSeat("P1"));
            assertEquals(1, session.getRegisteredCount());
            assertEquals(1, session.getAvailableSeats());
        }

        @Test
        @DisplayName("registration is rejected once capacity is reached")
        void rejectsReservationWhenFull() {
            ConferenceSession session = new ConferenceSession("S1", "Cloud Computing", 1);
            session.reserveSeat("P1");

            assertEquals(SeatReservationOutcome.SESSION_FULL, session.reserveSeat("P2"));
            assertFalse(session.isRegistered("P2"));
            assertEquals(0, session.getAvailableSeats());
        }

        @Test
        @DisplayName("cancelling a registration frees the seat")
        void cancellingFreesSeat() {
            ConferenceSession session = new ConferenceSession("S1", "Cloud Computing", 1);
            session.reserveSeat("P1");

            assertTrue(session.cancelSeat("P1"));
            assertFalse(session.cancelSeat("P1"));
            assertEquals(SeatReservationOutcome.RESERVED, session.reserveSeat("P2"));
        }

        @Test
        @DisplayName("capacity must be positive")
        void rejectsNonPositiveCapacity() {
            assertThrows(IllegalArgumentException.class, () -> new ConferenceSession("S1", "Cloud", 0));
        }
    }

    @Nested
    @DisplayName("concurrent behaviour")
    class Concurrent {

        @Test
        @DisplayName("200 concurrent registrations never exceed a capacity of 20")
        void neverExceedsCapacityUnderContention() throws Exception {
            ConferenceSession session = new ConferenceSession("S1", "Cloud Computing", 20);

            List<SeatReservationOutcome> outcomes = runConcurrently(200, i -> () -> session.reserveSeat("P" + i));

            assertEquals(20, count(outcomes, SeatReservationOutcome.RESERVED));
            assertEquals(180, count(outcomes, SeatReservationOutcome.SESSION_FULL));
            assertEquals(20, session.getRegisteredCount());
            assertEquals(0, session.getAvailableSeats());
        }

        @Test
        @DisplayName("the same participant racing on 50 threads is registered exactly once")
        void registersSameParticipantOnlyOnce() throws Exception {
            ConferenceSession session = new ConferenceSession("S1", "Cloud Computing", 10);

            List<SeatReservationOutcome> outcomes = runConcurrently(50, i -> () -> session.reserveSeat("P1"));

            assertEquals(1, count(outcomes, SeatReservationOutcome.RESERVED));
            assertEquals(49, count(outcomes, SeatReservationOutcome.ALREADY_REGISTERED));
            assertEquals(9, session.getAvailableSeats());
        }

        private List<SeatReservationOutcome> runConcurrently(
                int tasks, IntFunction<Callable<SeatReservationOutcome>> taskFactory) throws Exception {
            ExecutorService pool = Executors.newFixedThreadPool(16);
            CountDownLatch startGate = new CountDownLatch(1);
            try {
                List<Future<SeatReservationOutcome>> futures = new ArrayList<>();
                for (int i = 0; i < tasks; i++) {
                    Callable<SeatReservationOutcome> task = taskFactory.apply(i);
                    futures.add(pool.submit(() -> {
                        startGate.await();
                        return task.call();
                    }));
                }
                startGate.countDown();
                List<SeatReservationOutcome> outcomes = new ArrayList<>();
                for (Future<SeatReservationOutcome> future : futures) {
                    outcomes.add(future.get(10, TimeUnit.SECONDS));
                }
                return outcomes;
            } finally {
                pool.shutdownNow();
            }
        }

        private long count(List<SeatReservationOutcome> outcomes, SeatReservationOutcome wanted) {
            return outcomes.stream().filter(wanted::equals).count();
        }
    }
}

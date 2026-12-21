package com.university.conference.app;

import java.util.List;
import java.util.Map;

import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;

/**
 * Outcome of one run of the concurrent registration demo.
 *
 * @param results          every registration result, in completion order
 * @param statusCounts     how many requests ended in each status
 * @param seatsTaken       confirmed registrations per session id
 * @param capacities       capacity per session id
 * @param workerThreadsUsed distinct consumer threads that processed requests
 * @param elapsedMillis    wall-clock time for the whole run
 */
public record DemoReport(List<RegistrationResult> results, Map<RegistrationStatus, Long> statusCounts,
                         Map<String, Integer> seatsTaken, Map<String, Integer> capacities,
                         int workerThreadsUsed, long elapsedMillis) {

    /** True when no session holds more registrations than its capacity. */
    public boolean capacityRespected() {
        return seatsTaken.entrySet().stream()
                .allMatch(entry -> entry.getValue() <= capacities.get(entry.getKey()));
    }
}

package com.university.conference.common;

import java.util.Objects;

/**
 * The result of processing one {@link RegistrationRequest}.
 *
 * @param request     the request that was processed
 * @param status      what happened
 * @param message     human-readable explanation
 * @param processedBy name of the thread that processed the request (useful when demonstrating concurrency)
 */
public record RegistrationResult(RegistrationRequest request, RegistrationStatus status, String message,
                                 String processedBy) {

    public RegistrationResult {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(processedBy, "processedBy must not be null");
    }

    /** Creates a result attributed to the current thread. */
    public static RegistrationResult of(RegistrationRequest request, RegistrationStatus status, String message) {
        return new RegistrationResult(request, status, message, Thread.currentThread().getName());
    }

    public boolean isSuccessful() {
        return status.isSuccessful();
    }
}

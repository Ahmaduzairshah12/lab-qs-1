package com.university.conference.app;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;
import com.university.conference.registration.RegistrationProcessor;

/**
 * Decorator that adds a fixed delay before each registration, standing in for the database or
 * network call a real system would make. It makes the speed-up from concurrent processing visible.
 */
public class SimulatedLatencyProcessor implements RegistrationProcessor {

    private final RegistrationProcessor delegate;
    private final long latencyMillis;

    public SimulatedLatencyProcessor(RegistrationProcessor delegate, long latencyMillis) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        if (latencyMillis < 0) {
            throw new IllegalArgumentException("latencyMillis must not be negative");
        }
        this.latencyMillis = latencyMillis;
    }

    @Override
    public RegistrationResult process(RegistrationRequest request) {
        try {
            TimeUnit.MILLISECONDS.sleep(latencyMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return delegate.process(request);
    }
}

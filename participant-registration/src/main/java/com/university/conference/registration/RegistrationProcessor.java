package com.university.conference.registration;

import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;

/**
 * Processes one registration request synchronously. Implementations must be thread-safe,
 * because the asynchronous front ends call them from many worker threads at once.
 */
@FunctionalInterface
public interface RegistrationProcessor {

    RegistrationResult process(RegistrationRequest request);
}

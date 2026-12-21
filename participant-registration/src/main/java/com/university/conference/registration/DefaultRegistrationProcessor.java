package com.university.conference.registration;

import java.time.Clock;
import java.util.Objects;

import com.university.conference.common.RegistrationRequest;
import com.university.conference.common.RegistrationResult;
import com.university.conference.common.RegistrationStatus;
import com.university.conference.records.RegistrationRecord;
import com.university.conference.records.RegistrationRecordRepository;
import com.university.conference.session.SessionService;

/**
 * Core registration workflow: reserve a seat through the {@link SessionService}, then store a
 * {@link RegistrationRecord}. Depends only on the two module interfaces, never on their
 * implementations. If storing the record fails, the seat is released again so capacity is never lost.
 */
public class DefaultRegistrationProcessor implements RegistrationProcessor {

    private final SessionService sessionService;
    private final RegistrationRecordRepository recordRepository;
    private final Clock clock;

    public DefaultRegistrationProcessor(SessionService sessionService, RegistrationRecordRepository recordRepository,
                                        Clock clock) {
        this.sessionService = Objects.requireNonNull(sessionService, "sessionService must not be null");
        this.recordRepository = Objects.requireNonNull(recordRepository, "recordRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public RegistrationResult process(RegistrationRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        String participantId = request.participant().id();
        String sessionId = request.sessionId();

        return switch (sessionService.reserveSeat(sessionId, participantId)) {
            case RESERVED -> confirm(request);
            case ALREADY_REGISTERED -> RegistrationResult.of(request, RegistrationStatus.DUPLICATE,
                    participantId + " is already registered for " + sessionId);
            case SESSION_FULL -> RegistrationResult.of(request, RegistrationStatus.SESSION_FULL,
                    sessionId + " has no seats left");
            case SESSION_NOT_FOUND -> RegistrationResult.of(request, RegistrationStatus.SESSION_NOT_FOUND,
                    "No session with id " + sessionId);
        };
    }

    private RegistrationResult confirm(RegistrationRequest request) {
        RegistrationRecord record = null;
        try {
            record = recordRepository.create(request.participant(), request.sessionId(), clock.instant());
        } finally {
            if (record == null) {
                // Recording failed (any exception or error): give the seat back so capacity is not lost.
                sessionService.cancelSeat(request.sessionId(), request.participant().id());
            }
        }
        return RegistrationResult.of(request, RegistrationStatus.CONFIRMED, "Confirmed as " + record.recordId());
    }
}

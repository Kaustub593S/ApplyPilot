package com.applypilot.config;

import com.applypilot.enums.Status;
import com.applypilot.exceptions.IllegalStatusTransitionException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Component
public class ApplicationStateMachine {

    private static final Map<Status, Set<Status>> ALLOWED = new EnumMap<>(Status.class);

    static {
        ALLOWED.put(Status.SAVED,EnumSet.of(Status.ANALYZED, Status.ARCHIVED));
        ALLOWED.put(Status.ANALYZED,EnumSet.of(Status.TAILORED, Status.ARCHIVED));
        ALLOWED.put(Status.TAILORED,EnumSet.of(Status.READY_FOR_REVIEW, Status.ARCHIVED));
        ALLOWED.put(Status.READY_FOR_REVIEW,EnumSet.of(Status.APPLIED, Status.TAILORED, Status.FAILED));
        ALLOWED.put(Status.APPLIED,EnumSet.of(Status.INTERVIEW, Status.REJECTED, Status.GHOSTED));
        ALLOWED.put(Status.INTERVIEW,EnumSet.of(Status.OFFER, Status.REJECTED));
        ALLOWED.put(Status.FAILED,EnumSet.of(Status.READY_FOR_REVIEW, Status.ARCHIVED));
    }

    public boolean canTransition(Status from, Status to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public void assertCanTransition(Status from, Status to) {
        if (!canTransition(from, to)) {
            throw new IllegalStatusTransitionException(
                    "Cannot move application from " + from + " to " + to);
        }
    }
}
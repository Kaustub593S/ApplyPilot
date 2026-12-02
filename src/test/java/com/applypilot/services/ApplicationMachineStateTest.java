package com.applypilot.services;

import com.applypilot.config.ApplicationStateMachine;
import com.applypilot.enums.Status;
import com.applypilot.exceptions.IllegalStatusTransitionException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

class ApplicationStateMachineTest {
    private final ApplicationStateMachine sm = new ApplicationStateMachine();

    @Test
    void savedToAnalyzed_isAllowed() {
        assertThat(sm.canTransition(Status.SAVED, Status.ANALYZED)).isTrue();
    }

    @Test void savedToOffer_isRejected() {
        assertThatThrownBy(() -> sm.assertCanTransition(Status.SAVED, Status.OFFER))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test void terminalState_hasNoExits() {
        for (Status to : Status.values()) {
            assertThat(sm.canTransition(Status.OFFER, to)).isFalse();
        }
    }

    @Test void readyForReview_canGoBackToTailored() {
        assertThat(sm.canTransition(Status.READY_FOR_REVIEW, Status.TAILORED)).isTrue();
    }
}
package com.stockflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.stockflow.shared.web.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LoginAttemptsTest {

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @BeforeEach
    void startClock() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    void blocksAfterRepeatedFailuresUntilTheWindowEnds() {
        fail("ana", LoginAttempts.MAX_FAILURES);
        assertThatThrownBy(() -> attempts.begin("ana"))
                .isInstanceOfSatisfying(TooManyAttemptsException.class, e ->
                        assertThat(e.getRetryAfter()).isEqualTo(LoginAttempts.WINDOW));

        when(clock.instant()).thenReturn(START.plus(LoginAttempts.WINDOW).minus(Duration.ofSeconds(1)));
        assertThatThrownBy(() -> attempts.begin("ana")).isInstanceOf(TooManyAttemptsException.class);

        when(clock.instant()).thenReturn(START.plus(LoginAttempts.WINDOW));
        assertThatCode(() -> attempts.begin("ana")).doesNotThrowAnyException();
    }

    @Test
    void successStartsOver() {
        fail("ana", LoginAttempts.MAX_FAILURES - 1);
        attempts.begin("ana");
        attempts.succeeded("ana");

        assertThatCode(() -> fail("ana", LoginAttempts.MAX_FAILURES)).doesNotThrowAnyException();
    }

    @Test
    void doesNotAffectOthers() {
        fail("ana", LoginAttempts.MAX_FAILURES);
        assertThatCode(() -> attempts.begin("eva")).doesNotThrowAnyException();
    }

    private void fail(String key, int times) {
        for (int i = 0; i < times; i++) {
            attempts.begin(key);
        }
    }
}

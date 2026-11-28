package com.lifeos.identity.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lifeos.shared.web.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class AuthRateLimiterTest {

    @Test
    void blocksAfterMaxFailuresWithinWindowAndResetsAfterWindowOrReset() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-27T00:00:00Z"));
        AuthRateLimiter limiter = new AuthRateLimiter(3, Duration.ofMinutes(15), clock);

        String key = "login:127.0.0.1";
        limiter.checkAllowed(key);
        limiter.recordFailure(key);
        limiter.recordFailure(key);
        limiter.recordFailure(key);

        assertThatThrownBy(() -> limiter.checkAllowed(key))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Too many authentication attempts");

        // Advance past 15-minute window
        clock.advance(Duration.ofMinutes(16));
        assertThatCode(() -> limiter.checkAllowed(key)).doesNotThrowAnyException();

        // Explicit reset clears failures immediately
        limiter.recordFailure(key);
        limiter.recordFailure(key);
        limiter.recordFailure(key);
        limiter.reset(key);
        assertThatCode(() -> limiter.checkAllowed(key)).doesNotThrowAnyException();
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}

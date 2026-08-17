package com.modernize.platform.util;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.function.Predicate;

// Small, hand-rolled retry with exponential backoff - both Bedrock and Git
// calls were single-attempt before this (P1 fix), so one throttle or network
// blip failed the whole pipeline. Deliberately basic (no circuit breaker, no
// jitter) rather than pulling in resilience4j for what's meant to be a
// minimal safety net around two call sites.
@Slf4j
public final class RetryHelper {

    private RetryHelper() {
    }

    public static <T> T withRetry(int maxAttempts, Duration initialBackoff,
                                   Predicate<Exception> isRetryable, Callable<T> action) throws Exception {
        Duration backoff = initialBackoff;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return action.call();
            } catch (Exception e) {
                if (attempt == maxAttempts || !isRetryable.test(e)) {
                    throw e;
                }
                log.warn("Attempt {}/{} failed ({}: {}), retrying in {}",
                        attempt, maxAttempts, e.getClass().getSimpleName(), e.getMessage(), backoff);
                Thread.sleep(backoff.toMillis());
                backoff = backoff.multipliedBy(2);
            }
        }
        throw new IllegalStateException("unreachable");
    }
}

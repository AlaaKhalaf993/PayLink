package com.paylink.payments;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

/** Makes sure one request with the same key has the effect of one. */
public class IdempotencyService {

    public IdempotencyService(IdempotencyStore store, Clock clock, Duration timeToLive) {
    }

    /** Runs the action once per (account, key) and replays its response afterwards. */
    public String execute(UUID accountId, String key, String requestHash, Supplier<String> action) {
        throw new UnsupportedOperationException("not implemented yet");
    }
}
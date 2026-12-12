package com.paylink.payments;

import java.util.Optional;
import java.util.UUID;

/** Storage port. The database adapter relies on a unique constraint (account, key). */
public interface IdempotencyStore {

    Optional<IdempotencyRecord> find(UUID accountId, String key);

    /** Atomically inserts the record. Returns false if the key already exists. */
    boolean reserve(IdempotencyRecord record);

    void complete(UUID accountId, String key, String response);

    void release(UUID accountId, String key);
}
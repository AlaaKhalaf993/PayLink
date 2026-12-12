package com.paylink.payments;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Test double for the database store. Same atomic behaviour as a unique constraint. */
class InMemoryIdempotencyStore implements IdempotencyStore {

    private final Map<String, IdempotencyRecord> records = new ConcurrentHashMap<>();

    private static String id(UUID accountId, String key) {
        return accountId + "|" + key;
    }

    @Override
    public Optional<IdempotencyRecord> find(UUID accountId, String key) {
        return Optional.ofNullable(records.get(id(accountId, key)));
    }

    @Override
    public boolean reserve(IdempotencyRecord record) {
        return records.putIfAbsent(id(record.accountId(), record.key()), record) == null;
    }

    @Override
    public void complete(UUID accountId, String key, String response) {
        records.computeIfPresent(id(accountId, key), (id, old) -> old.withResponse(response));
    }

    @Override
    public void release(UUID accountId, String key) {
        records.remove(id(accountId, key));
    }
}
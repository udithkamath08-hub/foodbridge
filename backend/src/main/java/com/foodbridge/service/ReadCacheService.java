package com.foodbridge.service;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Lightweight short-TTL in-memory cache for read-heavy Admin & shared directory views.
 * Eliminates repeated cross-cloud MySQL round-trips while staying strictly consistent
 * because every mutating API request (POST/PUT/PATCH/DELETE) calls invalidateAll().
 */
@Service
public class ReadCacheService {

    private static final long DEFAULT_TTL_MS = 45_000L;

    private record Entry(Object value, long expiresAtMs) {}

    private final ConcurrentHashMap<String, Entry> store = new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    public <T> T getOrLoad(String key, Supplier<T> loader) {
        long now = System.currentTimeMillis();
        Entry existing = store.get(key);
        if (existing != null && now < existing.expiresAtMs()) {
            return (T) existing.value();
        }
        T fresh = loader.get();
        if (fresh != null) {
            store.put(key, new Entry(fresh, System.currentTimeMillis() + DEFAULT_TTL_MS));
        }
        return fresh;
    }

    public void invalidateAll() {
        store.clear();
    }
}

package com.example.typeahead.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryCacheNode implements CacheNode {

    private final String name;
    private final Map<String, CacheEntry> storage = new ConcurrentHashMap<>();

    public InMemoryCacheNode(String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public List<String> get(String key) {
        CacheEntry entry = storage.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.isExpired()) {
            storage.remove(key);
            return null;
        }
        return entry.value;
    }

    @Override
    public void put(String key, List<String> value, long ttlSeconds) {
        storage.put(key, new CacheEntry(value, ttlSeconds));
    }

    @Override
    public void invalidate(String key) {
        storage.remove(key);
    }

    @Override
    public void clear() {
        storage.clear();
    }

    @Override
    public boolean isHealthy() {
        return true;
    }

    private static class CacheEntry {
        final List<String> value;
        final long expiryTimeMillis;

        CacheEntry(List<String> value, long ttlSeconds) {
            this.value = value;
            this.expiryTimeMillis = System.currentTimeMillis() + (ttlSeconds * 1000);
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiryTimeMillis;
        }
    }
}

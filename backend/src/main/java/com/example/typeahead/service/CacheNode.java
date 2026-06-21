package com.example.typeahead.service;

import java.util.List;

public interface CacheNode {
    String getName();
    List<String> get(String key);
    void put(String key, List<String> value, long ttlSeconds);
    void invalidate(String key);
    void clear();
    boolean isHealthy();
}

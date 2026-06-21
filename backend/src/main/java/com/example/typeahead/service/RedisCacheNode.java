package com.example.typeahead.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class RedisCacheNode implements CacheNode {

    private final String name;
    private final StringRedisTemplate redisTemplate;
    private boolean healthy = true;

    public RedisCacheNode(String name, StringRedisTemplate redisTemplate) {
        this.name = name;
        this.redisTemplate = redisTemplate;
    }

    private String getRedisKey(String key) {
        return "typeahead:node:" + name + ":" + key;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public List<String> get(String key) {
        try {
            String val = redisTemplate.opsForValue().get(getRedisKey(key));
            if (val == null) {
                return null;
            }
            if (val.isEmpty()) {
                return Collections.emptyList();
            }
            return Arrays.asList(val.split("\n"));
        } catch (Exception e) {
            healthy = false;
            return null;
        }
    }

    @Override
    public void put(String key, List<String> value, long ttlSeconds) {
        try {
            String val = String.join("\n", value);
            redisTemplate.opsForValue().set(getRedisKey(key), val, Duration.ofSeconds(ttlSeconds));
            healthy = true;
        } catch (Exception e) {
            healthy = false;
        }
    }

    @Override
    public void invalidate(String key) {
        try {
            redisTemplate.delete(getRedisKey(key));
            healthy = true;
        } catch (Exception e) {
            healthy = false;
        }
    }

    @Override
    public void clear() {
        try {
            // Delete keys matching the pattern
            var keys = redisTemplate.keys("typeahead:node:" + name + ":*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            healthy = true;
        } catch (Exception e) {
            healthy = false;
        }
    }

    @Override
    public boolean isHealthy() {
        return healthy;
    }
}

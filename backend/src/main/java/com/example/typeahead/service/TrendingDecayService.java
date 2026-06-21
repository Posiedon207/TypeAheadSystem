package com.example.typeahead.service;

import com.example.typeahead.repository.SearchSuggestionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class TrendingDecayService {

    private final SearchSuggestionRepository repository;
    private final ConsistentHashRingManager cacheManager;
    private final StringRedisTemplate redisTemplate;
    private final ReentrantLock localLock = new ReentrantLock();

    @Autowired
    public TrendingDecayService(SearchSuggestionRepository repository,
                                 ConsistentHashRingManager cacheManager,
                                 Optional<StringRedisTemplate> redisTemplate) {
        this.repository = repository;
        this.cacheManager = cacheManager;
        this.redisTemplate = redisTemplate.orElse(null);
    }

    // Decay the trending scores periodically. For demonstration, we run this every 60 seconds.
    // In production, this might run hourly or daily.
    @Scheduled(initialDelay = 10000, fixedRate = 60000)
    public void decayTrendingScores() {
        boolean lockAcquired = false;

        if (cacheManager.isUsingRedis() && redisTemplate != null) {
            // Redis-based distributed locking (equivalent to a ShedLock / Redisson lock)
            try {
                Boolean success = redisTemplate.opsForValue().setIfAbsent(
                        "lock:decay_scheduler",
                        "locked_by_node",
                        Duration.ofSeconds(30) // Lock expires after 30 seconds
                );
                lockAcquired = (success != null && success);
            } catch (Exception e) {
                System.err.println(">>> [DecayService] Redis connection error during lock acquisition: " + e.getMessage());
            }
        } else {
            // Local fallback locking
            lockAcquired = localLock.tryLock();
        }

        if (!lockAcquired) {
            System.out.println(">>> [DecayService] Lock not acquired. Skipping decay run (another node or process is running it).");
            return;
        }

        try {
            System.out.println(">>> [DecayService] Acquired lock. Running trending score decay (decay factor = 0.9)...");
            // Decay by 10%
            int updatedRows = repository.decayTrendingScores(0.9);
            System.out.println(">>> [DecayService] Decay completed. Updated " + updatedRows + " search suggestion records.");

            // Because rankings changed globally, we clear/invalidate the caches to reflect new rankings
            System.out.println(">>> [DecayService] Invalidate all cache nodes to reload decayed rankings.");
            cacheManager.clearAllCaches();

        } finally {
            // Release the lock
            if (cacheManager.isUsingRedis() && redisTemplate != null) {
                try {
                    redisTemplate.delete("lock:decay_scheduler");
                } catch (Exception e) {
                    System.err.println(">>> [DecayService] Error releasing Redis lock: " + e.getMessage());
                }
            } else {
                if (localLock.isHeldByCurrentThread()) {
                    localLock.unlock();
                }
            }
        }
    }
}

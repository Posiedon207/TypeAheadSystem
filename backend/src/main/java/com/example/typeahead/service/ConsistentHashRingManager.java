package com.example.typeahead.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;

import java.net.Socket;
import java.util.*;

@Service
public class ConsistentHashRingManager {

    private final StringRedisTemplate redisTemplate;
    private final ConsistentHashRing hashRing;
    private final Map<String, CacheNode> nodeMap = new HashMap<>();
    private final List<String> physicalNodes = Arrays.asList("CacheNode-Alpha", "CacheNode-Beta", "CacheNode-Gamma");
    private boolean isUsingRedis = false;

    @Autowired
    public ConsistentHashRingManager(Optional<StringRedisTemplate> redisTemplate) {
        this.redisTemplate = redisTemplate.orElse(null);
        // Initialize hash ring with 100 virtual nodes per physical node
        this.hashRing = new ConsistentHashRing(100);
    }

    @PostConstruct
    public void init() {
        // Test Redis availability
        try (Socket socket = new Socket("localhost", 6379)) {
            if (redisTemplate != null) {
                isUsingRedis = true;
                System.out.println(">>> [CacheManager] Redis detected on localhost:6379. Initializing Redis Cache Nodes.");
            }
        } catch (Exception e) {
            // Redis is not running
        }

        if (!isUsingRedis) {
            System.out.println(">>> [CacheManager] Redis NOT detected. Initializing In-Memory Cache Nodes.");
        }

        for (String nodeName : physicalNodes) {
            CacheNode node;
            if (isUsingRedis) {
                node = new RedisCacheNode(nodeName, redisTemplate);
            } else {
                node = new InMemoryCacheNode(nodeName);
            }
            nodeMap.put(nodeName, node);
            hashRing.addNode(nodeName);
        }
    }

    public CacheNode getNodeForKey(String key) {
        String nodeName = hashRing.routeKey(key);
        if (nodeName == null) {
            return null;
        }
        return nodeMap.get(nodeName);
    }

    public List<String> getPhysicalNodes() {
        return physicalNodes;
    }

    public boolean isUsingRedis() {
        return isUsingRedis;
    }

    public SortedMap<Long, String> getRingLayout() {
        return hashRing.getCircle();
    }

    public void clearAllCaches() {
        for (CacheNode node : nodeMap.values()) {
            node.clear();
        }
    }
}

package com.example.typeahead.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;

@Service
public class BatchWriteService {

    private final JdbcTemplate jdbcTemplate;
    private final ConsistentHashRingManager cacheManager;
    private final AtomicReference<ConcurrentHashMap<String, LongAdder>> bufferRef =
            new AtomicReference<>(new ConcurrentHashMap<>());
    private final AtomicLong writeRequestsCount = new AtomicLong(0);
    private final AtomicLong dbWritesCount = new AtomicLong(0);

    private boolean isH2Database = false;

    @Autowired
    public BatchWriteService(JdbcTemplate jdbcTemplate, ConsistentHashRingManager cacheManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.cacheManager = cacheManager;
        try (java.sql.Connection conn = jdbcTemplate.getDataSource().getConnection()) {
            String dbProduct = conn.getMetaData().getDatabaseProductName();
            if (dbProduct != null && dbProduct.toLowerCase().contains("h2")) {
                this.isH2Database = true;
                System.out.println(">>> [BatchWriteService] H2 Database detected. Using MERGE SQL fallback.");
            }
        } catch (Exception e) {
            // default to false (PostgreSQL)
        }
    }

    public void enqueueSearch(String query) {
        if (query == null || query.strip().isEmpty()) {
            return;
        }
        String normalized = query.strip();
        bufferRef.get().computeIfAbsent(normalized, k -> new LongAdder()).increment();
        writeRequestsCount.incrementAndGet();
    }

    @Scheduled(fixedRate = 5000) // Flush every 5 seconds
    public void flush() {
        ConcurrentHashMap<String, LongAdder> oldBuffer = bufferRef.getAndSet(new ConcurrentHashMap<>());
        if (oldBuffer.isEmpty()) {
            return;
        }

        List<Map.Entry<String, LongAdder>> entries = new ArrayList<>(oldBuffer.entrySet());
        String sql;
        if (isH2Database) {
            sql = "MERGE INTO search_suggestions t USING (VALUES (?, ?, ?, ?)) s(query, total_count, trending_score, last_searched_at) " +
                    "ON t.query = s.query " +
                    "WHEN MATCHED THEN UPDATE SET t.total_count = t.total_count + s.total_count, t.trending_score = t.trending_score + s.trending_score, t.last_searched_at = s.last_searched_at " +
                    "WHEN NOT MATCHED THEN INSERT (query, total_count, trending_score, last_searched_at) VALUES (s.query, s.total_count, s.trending_score, s.last_searched_at)";
        } else {
            sql = "INSERT INTO search_suggestions (query, total_count, trending_score, last_searched_at) " +
                    "VALUES (?, ?, ?, ?) " +
                    "ON CONFLICT (query) DO UPDATE SET " +
                    "total_count = total_count + EXCLUDED.total_count, " +
                    "trending_score = trending_score + EXCLUDED.trending_score, " +
                    "last_searched_at = EXCLUDED.last_searched_at";
        }

        try {
            LocalDateTime now = LocalDateTime.now();
            jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
                @Override
                public void setValues(PreparedStatement ps, int i) throws SQLException {
                    Map.Entry<String, LongAdder> entry = entries.get(i);
                    long count = entry.getValue().sum();
                    ps.setString(1, entry.getKey());
                    ps.setLong(2, count);
                    // Boost recent activity: 10 points per search
                    ps.setDouble(3, count * 10.0);
                    ps.setObject(4, now);
                }

                @Override
                public int getBatchSize() {
                    return entries.size();
                }
            });

            dbWritesCount.addAndGet(entries.size());

            // Invalidate the cache for the queries that were updated to keep suggestions fresh
            for (Map.Entry<String, LongAdder> entry : entries) {
                String term = entry.getKey().toLowerCase();
                // Since matching prefixes would change, we invalidate the cache for all prefixes of this term
                // To keep it simple and performant, we invalidate prefix keys of length 1 to 5
                for (int len = 1; len <= Math.min(term.length(), 5); len++) {
                    String prefix = term.substring(0, len);
                    CacheNode node = cacheManager.getNodeForKey(prefix);
                    if (node != null) {
                        node.invalidate("basic:" + prefix);
                        node.invalidate("enhanced:" + prefix);
                    }
                }
            }

        } catch (Exception e) {
            System.err.println(">>> [BatchWriteService] Error flushing batch writes: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public long getWriteRequestsCount() {
        return writeRequestsCount.get();
    }

    public long getDbWritesCount() {
        return dbWritesCount.get();
    }
}

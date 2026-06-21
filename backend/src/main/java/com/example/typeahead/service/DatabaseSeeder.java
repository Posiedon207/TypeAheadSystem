package com.example.typeahead.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class DatabaseSeeder implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public DatabaseSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) throws Exception {
        // Check if table is empty
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM search_suggestions", Integer.class);
        if (count != null && count > 0) {
            System.out.println(">>> [DatabaseSeeder] Database already contains " + count + " suggestions. Skipping seeding.");
            return;
        }

        System.out.println(">>> [DatabaseSeeder] Seeding database with 100,000 unique search queries...");
        long startTime = System.currentTimeMillis();

        // Vocabularies to build technical queries
        String[] subjects = {"Java", "Spring Boot", "React", "TypeScript", "Redis", "PostgreSQL", "Docker", "Kubernetes", "Next.js", "Vite", "Node.js", "Python", "Rust", "Golang", "AWS", "Google Cloud", "Kafka", "Elasticsearch", "Cassandra", "MongoDB"};
        String[] concepts = {"consistent hashing", "distributed system", "caching strategy", "low latency API", "prefix search", "typeahead design", "batch writes", "concurrency map", "b-tree indexing", "load balancing", "graphql resolver", "jwt auth", "oauth flow", "websocket chat", "docker compose", "ci cd pipeline", "sql optimization", "microservices", "garbage collection", "memory leak"};
        String[] intents = {"tutorial", "best practices", "guide", "implementation", "deep dive", "crash course", "project setup", "configuration", "code examples", "debugging", "profiling", "benchmarks", "architecture", "interview questions", "deployment", "migration", "security", "error handling", "performance tuning", "real world example"};

        List<String> queryList = new ArrayList<>();
        Random rand = new Random();

        // 1. Prepopulate specific seed queries to make it easy to search
        String[] manualQueries = {
                "java spring boot tutorial", "java consistent hashing", "redis cache suggestions", 
                "postgresql prefix matching index", "react glassmorphism buttons", "low latency typeahead api",
                "high throughput batch writes", "distributed lock shedlock", "trending search decay formula"
        };
        for (String q : manualQueries) {
            queryList.add(q.toLowerCase());
        }

        // 2. Generate combinations up to 100,000
        int queryId = 1;
        while (queryList.size() < 100000) {
            String subject = subjects[rand.nextInt(subjects.length)];
            String concept = concepts[rand.nextInt(concepts.length)];
            String intent = intents[rand.nextInt(intents.length)];
            
            String query;
            int style = rand.nextInt(3);
            if (style == 0) {
                query = subject + " " + concept + " " + intent;
            } else if (style == 1) {
                query = concept + " in " + subject + " " + intent;
            } else {
                query = subject + " " + intent + " for " + concept;
            }

            // Append a unique sequential query ID to guarantee absolute uniqueness
            query = query + " " + queryId;
            queryList.add(query.toLowerCase());
            queryId++;
        }

        String sql = "INSERT INTO search_suggestions (query, total_count, trending_score, last_searched_at) VALUES (?, ?, ?, ?)";
        int batchSize = 5000;
        int totalRows = queryList.size();

        for (int i = 0; i < totalRows; i += batchSize) {
            int end = Math.min(i + batchSize, totalRows);
            List<String> subList = queryList.subList(i, end);

            jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
                @Override
                public void setValues(PreparedStatement ps, int j) throws SQLException {
                    String queryText = subList.get(j);
                    ps.setString(1, queryText);
                    
                    // Popularities: Pareto curve simulation
                    long totalCount = (long) (Math.pow(10, rand.nextDouble() * 3.5)); // 1 to 3162
                    double trendingScore = rand.nextDouble() > 0.95 ? rand.nextDouble() * 500.0 : 0.0;
                    
                    ps.setLong(2, totalCount);
                    ps.setDouble(3, trendingScore);
                    
                    LocalDateTime time = LocalDateTime.now().minusDays(rand.nextInt(30)).minusMinutes(rand.nextInt(1440));
                    ps.setTimestamp(4, Timestamp.valueOf(time));
                }

                @Override
                public int getBatchSize() {
                    return subList.size();
                }
            });
            
            System.out.println(">>> [DatabaseSeeder] Seeded " + end + " / " + totalRows + " rows...");
        }

        long duration = System.currentTimeMillis() - startTime;
        System.out.println(">>> [DatabaseSeeder] Finished seeding " + totalRows + " queries successfully in " + duration + " ms.");
    }
}

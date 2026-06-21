package com.example.typeahead.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "search_suggestions", indexes = {
    @Index(name = "idx_search_suggestions_query_prefix", columnList = "query"),
    @Index(name = "idx_search_suggestions_ranking", columnList = "total_count, trending_score")
})
public class SearchSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "query", nullable = false, unique = true)
    private String query;

    @Column(name = "total_count", nullable = false)
    private Long totalCount = 0L;

    @Column(name = "trending_score", nullable = false)
    private Double trendingScore = 0.0;

    @Column(name = "last_searched_at", nullable = false)
    private LocalDateTime lastSearchedAt = LocalDateTime.now();

    public SearchSuggestion() {
    }

    public SearchSuggestion(String query, Long totalCount, Double trendingScore, LocalDateTime lastSearchedAt) {
        this.query = query;
        this.totalCount = totalCount;
        this.trendingScore = trendingScore;
        this.lastSearchedAt = lastSearchedAt;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public Long getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(Long totalCount) {
        this.totalCount = totalCount;
    }

    public Double getTrendingScore() {
        return trendingScore;
    }

    public void setTrendingScore(Double trendingScore) {
        this.trendingScore = trendingScore;
    }

    public LocalDateTime getLastSearchedAt() {
        return lastSearchedAt;
    }

    public void setLastSearchedAt(LocalDateTime lastSearchedAt) {
        this.lastSearchedAt = lastSearchedAt;
    }
}

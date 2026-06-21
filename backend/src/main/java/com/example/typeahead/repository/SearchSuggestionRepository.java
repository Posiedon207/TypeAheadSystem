package com.example.typeahead.repository;

import com.example.typeahead.model.SearchSuggestion;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface SearchSuggestionRepository extends JpaRepository<SearchSuggestion, Long> {

    Optional<SearchSuggestion> findByQueryIgnoreCase(String query);
    
    // Basic Mode (sorted by overall count)
    @Query("SELECT s FROM SearchSuggestion s WHERE LOWER(s.query) LIKE LOWER(CONCAT(:prefix, '%')) ORDER BY s.totalCount DESC")
    List<SearchSuggestion> findPrefixSuggestionsBasic(@Param("prefix") String prefix, Pageable pageable);

    @Query("SELECT s FROM SearchSuggestion s ORDER BY s.totalCount DESC")
    List<SearchSuggestion> findGlobalTrendingBasic(Pageable pageable);

    // Enhanced Mode (sorted by composite score)
    @Query("SELECT s FROM SearchSuggestion s WHERE LOWER(s.query) LIKE LOWER(CONCAT(:prefix, '%')) ORDER BY (s.totalCount + s.trendingScore) DESC")
    List<SearchSuggestion> findPrefixSuggestionsEnhanced(@Param("prefix") String prefix, Pageable pageable);

    @Query("SELECT s FROM SearchSuggestion s ORDER BY (s.totalCount + s.trendingScore) DESC")
    List<SearchSuggestion> findGlobalTrendingEnhanced(Pageable pageable);

    @Modifying
    @Transactional
    @Query("UPDATE SearchSuggestion s SET s.trendingScore = s.trendingScore * :decayFactor WHERE s.trendingScore > 0")
    int decayTrendingScores(@Param("decayFactor") Double decayFactor);
}

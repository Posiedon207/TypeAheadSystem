package com.example.typeahead.service;

import com.example.typeahead.model.SearchSuggestion;
import com.example.typeahead.repository.SearchSuggestionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SearchSuggestionService {

    private final SearchSuggestionRepository repository;
    private final ConsistentHashRingManager cacheManager;
    private final BatchWriteService batchWriteService;

    @Autowired
    public SearchSuggestionService(SearchSuggestionRepository repository,
                                   ConsistentHashRingManager cacheManager,
                                   BatchWriteService batchWriteService) {
        this.repository = repository;
        this.cacheManager = cacheManager;
        this.batchWriteService = batchWriteService;
    }

    public List<String> getSuggestions(String prefix, String mode) {
        String activeMode = (mode == null || (!mode.equalsIgnoreCase("basic") && !mode.equalsIgnoreCase("enhanced"))) 
                ? "enhanced" : mode.toLowerCase();

        // If empty, return global trending suggestions from DB
        if (prefix == null || prefix.strip().isEmpty()) {
            List<SearchSuggestion> dbTrending = activeMode.equals("basic")
                    ? repository.findGlobalTrendingBasic(PageRequest.of(0, 10))
                    : repository.findGlobalTrendingEnhanced(PageRequest.of(0, 10));
            return dbTrending.stream()
                    .map(SearchSuggestion::getQuery)
                    .collect(Collectors.toList());
        }

        String normalizedPrefix = prefix.trim().toLowerCase();
        String cacheKey = activeMode + ":" + normalizedPrefix;
        CacheNode node = cacheManager.getNodeForKey(normalizedPrefix);

        if (node != null) {
            List<String> cached = node.get(cacheKey);
            if (cached != null) {
                return cached;
            }
        }

        // Cache MISS - Fallback to Database
        List<SearchSuggestion> dbSuggestions = activeMode.equals("basic")
                ? repository.findPrefixSuggestionsBasic(normalizedPrefix, PageRequest.of(0, 10))
                : repository.findPrefixSuggestionsEnhanced(normalizedPrefix, PageRequest.of(0, 10));
        List<String> suggestionStrings = dbSuggestions.stream()
                .map(SearchSuggestion::getQuery)
                .collect(Collectors.toList());

        // Cache suggestions on mapped node
        if (node != null) {
            node.put(cacheKey, suggestionStrings, 60); // 60 seconds TTL
        }

        return suggestionStrings;
    }

    public CacheDebugResult debugCache(String prefix, String mode) {
        String activeMode = (mode == null || (!mode.equalsIgnoreCase("basic") && !mode.equalsIgnoreCase("enhanced"))) 
                ? "enhanced" : mode.toLowerCase();

        if (prefix == null || prefix.strip().isEmpty()) {
            return new CacheDebugResult("N/A", "MISS", List.of(), "Empty Prefix");
        }

        String normalizedPrefix = prefix.trim().toLowerCase();
        String cacheKey = activeMode + ":" + normalizedPrefix;
        CacheNode node = cacheManager.getNodeForKey(normalizedPrefix);
        if (node == null) {
            return new CacheDebugResult("None", "MISS", List.of(), "No Active Node");
        }

        List<String> cached = node.get(cacheKey);
        boolean isHit = (cached != null);

        List<String> suggestions = isHit ? cached : getSuggestions(prefix, activeMode);

        return new CacheDebugResult(
                node.getName(),
                isHit ? "HIT" : "MISS",
                suggestions,
                cacheManager.isUsingRedis() ? "Redis Cluster Partition" : "In-Memory Simulation"
        );
    }

    public void recordSearch(String query) {
        batchWriteService.enqueueSearch(query);
    }

    public record CacheDebugResult(
            String nodeName,
            String status,
            List<String> suggestions,
            String storageType
    ) {}
}

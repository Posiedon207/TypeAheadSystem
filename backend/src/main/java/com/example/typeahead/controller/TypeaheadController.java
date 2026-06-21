package com.example.typeahead.controller;

import com.example.typeahead.service.ConsistentHashRingManager;
import com.example.typeahead.service.SearchSuggestionService;
import com.example.typeahead.service.BatchWriteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class TypeaheadController {

    private final SearchSuggestionService suggestionService;
    private final ConsistentHashRingManager cacheRingManager;
    private final BatchWriteService batchWriteService;

    @Autowired
    public TypeaheadController(SearchSuggestionService suggestionService,
                               ConsistentHashRingManager cacheRingManager,
                               BatchWriteService batchWriteService) {
        this.suggestionService = suggestionService;
        this.cacheRingManager = cacheRingManager;
        this.batchWriteService = batchWriteService;
    }

    @GetMapping("/suggest")
    public ResponseEntity<List<String>> suggest(
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "mode", defaultValue = "enhanced") String mode) {
        List<String> suggestions = suggestionService.getSuggestions(query, mode);
        return ResponseEntity.ok(suggestions);
    }

    @PostMapping("/search")
    public ResponseEntity<Map<String, String>> search(@RequestBody Map<String, String> body) {
        String query = body.get("query");
        if (query == null) {
            query = body.get("q");
        }
        if (query != null && !query.strip().isEmpty()) {
            suggestionService.recordSearch(query);
        }
        return ResponseEntity.ok(Map.of("message", "Searched"));
    }

    @GetMapping("/cache/debug")
    public ResponseEntity<Map<String, Object>> cacheDebug(
            @RequestParam("prefix") String prefix,
            @RequestParam(value = "mode", defaultValue = "enhanced") String mode) {
        SearchSuggestionService.CacheDebugResult debugResult = suggestionService.debugCache(prefix, mode);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("prefix", prefix);
        response.put("routedNode", debugResult.nodeName());
        response.put("cacheStatus", debugResult.status());
        response.put("suggestions", debugResult.suggestions());
        response.put("storageType", debugResult.storageType());

        // Add metrics for the UI dashboard
        response.put("isUsingRedis", cacheRingManager.isUsingRedis());
        response.put("physicalNodes", cacheRingManager.getPhysicalNodes());
        response.put("totalSearchRequests", batchWriteService.getWriteRequestsCount());
        response.put("totalDbWrites", batchWriteService.getDbWritesCount());

        return ResponseEntity.ok(response);
    }
}

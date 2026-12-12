package com.placeprep.controller;

import com.placeprep.model.User;
import com.placeprep.security.CurrentUser;
import com.placeprep.service.IntelligenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/intelligence")
public class IntelligenceController {

    private final IntelligenceService intelligenceService;

    public IntelligenceController(IntelligenceService intelligenceService) {
        this.intelligenceService = intelligenceService;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", intelligenceService.getIntelligenceOverview(user)));
    }

    @GetMapping("/revision-queue")
    public ResponseEntity<Map<String, Object>> getRevisionQueue(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", intelligenceService.getRevisionQueue(user)));
    }

    @PostMapping("/revision/review")
    public ResponseEntity<Map<String, Object>> submitRevisionReview(
            @CurrentUser User user,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", intelligenceService.submitRevisionReview(user, body)));
    }

    @GetMapping("/practice-recommendation")
    public ResponseEntity<Map<String, Object>> getPracticeRecommendation(
            @CurrentUser User user,
            @RequestParam(required = false) String skillKey
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", intelligenceService.getAdaptivePracticeRecommendation(user, skillKey)));
    }
}

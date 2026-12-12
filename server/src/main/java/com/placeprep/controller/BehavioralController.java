package com.placeprep.controller;

import com.placeprep.model.User;
import com.placeprep.security.CurrentUser;
import com.placeprep.service.BehavioralService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/behavioral")
public class BehavioralController {

    private final BehavioralService behavioralService;

    public BehavioralController(BehavioralService behavioralService) {
        this.behavioralService = behavioralService;
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> getState(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", behavioralService.getBehavioralState(user)));
    }

    @PutMapping("/commitment")
    public ResponseEntity<Map<String, Object>> updateCommitment(
            @CurrentUser User user,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", behavioralService.updateCommitment(user, body)));
    }

    @PostMapping("/recovery/accept")
    public ResponseEntity<Map<String, Object>> acceptRecovery(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", behavioralService.acceptRecoveryPlan(user)));
    }

    @PostMapping("/reflections")
    public ResponseEntity<Map<String, Object>> saveReflection(
            @CurrentUser User user,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", behavioralService.saveWeeklyReflection(user, body)));
    }
}

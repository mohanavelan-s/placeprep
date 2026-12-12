package com.placeprep.controller;

import com.placeprep.model.User;
import com.placeprep.security.CurrentUser;
import com.placeprep.service.InterviewStudioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/interview")
public class InterviewStudioController {

    private final InterviewStudioService interviewStudioService;

    public InterviewStudioController(InterviewStudioService interviewStudioService) {
        this.interviewStudioService = interviewStudioService;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", interviewStudioService.getStudioOverview(user)));
    }

    @PostMapping("/sessions")
    public ResponseEntity<Map<String, Object>> startSession(
            @CurrentUser User user,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        return new ResponseEntity<>(Map.of("success", true, "data", interviewStudioService.startSession(user, body)), HttpStatus.CREATED);
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<Map<String, Object>> getSession(
            @CurrentUser User user,
            @PathVariable UUID sessionId
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", interviewStudioService.getSessionDetail(user, sessionId)));
    }

    @PostMapping("/sessions/{sessionId}/respond")
    public ResponseEntity<Map<String, Object>> respond(
            @CurrentUser User user,
            @PathVariable UUID sessionId,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", interviewStudioService.submitResponse(user, sessionId, body)));
    }

    @PostMapping("/sessions/{sessionId}/complete")
    public ResponseEntity<Map<String, Object>> complete(
            @CurrentUser User user,
            @PathVariable UUID sessionId
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", interviewStudioService.completeSession(user, sessionId)));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Map<String, Object>> delete(
            @CurrentUser User user,
            @PathVariable UUID sessionId
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", interviewStudioService.deleteSession(user, sessionId)));
    }
}

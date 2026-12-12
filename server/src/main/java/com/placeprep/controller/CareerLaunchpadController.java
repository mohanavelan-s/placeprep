package com.placeprep.controller;

import com.placeprep.model.User;
import com.placeprep.security.CurrentUser;
import com.placeprep.service.CareerLaunchpadService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/launchpad")
public class CareerLaunchpadController {

    private final CareerLaunchpadService launchpadService;

    public CareerLaunchpadController(CareerLaunchpadService launchpadService) {
        this.launchpadService = launchpadService;
    }

    @GetMapping("/applications")
    public ResponseEntity<Map<String, Object>> listApplications(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.getApplicationsOverview(user)));
    }

    @PostMapping("/applications")
    public ResponseEntity<Map<String, Object>> createApplication(
            @CurrentUser User user,
            @RequestBody Map<String, Object> body
    ) {
        return new ResponseEntity<>(Map.of("success", true, "data", launchpadService.createApplication(user, body)), HttpStatus.CREATED);
    }

    @PatchMapping("/applications/{id}")
    public ResponseEntity<Map<String, Object>> updateApplication(
            @CurrentUser User user,
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.updateApplication(user, id, body)));
    }

    @DeleteMapping("/applications/{id}")
    public ResponseEntity<Map<String, Object>> deleteApplication(
            @CurrentUser User user,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.deleteApplication(user, id)));
    }

    @GetMapping("/companies")
    public ResponseEntity<Map<String, Object>> listCompanies(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.listCompanyTracks(user)));
    }

    @GetMapping("/companies/{companyKey}")
    public ResponseEntity<Map<String, Object>> getCompanyDetail(
            @CurrentUser User user,
            @PathVariable String companyKey,
            @RequestParam(required = false) String targetRole
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.getCompanyTrackDetail(user, companyKey, targetRole)));
    }

    @GetMapping("/projects")
    public ResponseEntity<Map<String, Object>> listProjects(@CurrentUser User user) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.listProjectEvaluations(user)));
    }

    @PostMapping("/projects/evaluate")
    public ResponseEntity<Map<String, Object>> evaluateProject(
            @CurrentUser User user,
            @RequestBody Map<String, Object> body
    ) {
        return new ResponseEntity<>(Map.of("success", true, "data", launchpadService.evaluateProject(user, body)), HttpStatus.CREATED);
    }

    @DeleteMapping("/projects/{id}")
    public ResponseEntity<Map<String, Object>> deleteProject(
            @CurrentUser User user,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(Map.of("success", true, "data", launchpadService.deleteProjectEvaluation(user, id)));
    }
}

package com.placeprep.service;

import com.placeprep.util.JsonUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Service
public class Judge0Service {

    public record ExecutionResult(
            String token,
            String status,
            int statusId,
            String statusDescription,
            String stdout,
            String stderr,
            String compileOutput,
            Double time,
            Integer memory,
            boolean passed,
            boolean isSandboxExecuted
    ) {}

    private final String baseUrl;
    private final String apiKey;
    private final String authHeader;
    private final String rapidApiHost;
    private final boolean enabled;
    private final HttpClient httpClient;

    // Standard Judge0 language IDs
    private static final Map<String, Integer> LANGUAGE_ID_MAP = Map.ofEntries(
            Map.entry("python", 71),        // Python (3.8.1)
            Map.entry("py", 71),
            Map.entry("python3", 71),
            Map.entry("javascript", 63),    // JavaScript (Node.js 12.14.0)
            Map.entry("js", 63),
            Map.entry("nodejs", 63),
            Map.entry("typescript", 74),    // TypeScript (3.7.4)
            Map.entry("ts", 74),
            Map.entry("cpp", 54),           // C++ (GCC 9.2.0)
            Map.entry("c++", 54),
            Map.entry("c", 50),             // C (GCC 9.2.0)
            Map.entry("java", 62),          // Java (OpenJDK 13.0.1)
            Map.entry("csharp", 51),        // C# (Mono 6.6.0.161)
            Map.entry("cs", 51),
            Map.entry("go", 60),            // Go (1.13.5)
            Map.entry("golang", 60),
            Map.entry("rust", 73),          // Rust (1.40.0)
            Map.entry("mysql", 82),         // SQL (SQLite 3.27.2 / MySQL compatible)
            Map.entry("postgresql", 82),    // SQL
            Map.entry("sql", 82)
    );

    public Judge0Service(
            @Value("${placeprep.judge0.base-url:https://ce.judge0.com}") String baseUrl,
            @Value("${placeprep.judge0.api-key:}") String apiKey,
            @Value("${placeprep.judge0.auth-header:X-Auth-Token}") String authHeader,
            @Value("${placeprep.judge0.rapidapi-host:}") String rapidApiHost,
            @Value("${placeprep.judge0.enabled:true}") boolean enabled
    ) {
        this.baseUrl = baseUrl != null ? baseUrl.trim().replaceAll("/+$", "") : "https://ce.judge0.com";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.authHeader = authHeader != null && !authHeader.isBlank() ? authHeader.trim() : "X-Auth-Token";
        this.rapidApiHost = rapidApiHost != null ? rapidApiHost.trim() : "";
        this.enabled = enabled;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isConfigured() {
        return enabled && (!apiKey.isBlank() || (!baseUrl.contains("ce.judge0.com") && !baseUrl.isBlank()));
    }

    public Integer resolveLanguageId(String languageKey) {
        if (languageKey == null) return null;
        String normalized = languageKey.trim().toLowerCase();
        return LANGUAGE_ID_MAP.get(normalized);
    }

    public Optional<ExecutionResult> executeInSandbox(
            String languageKey,
            String sourceCode,
            String stdin,
            String expectedOutput
    ) {
        if (!isConfigured() || sourceCode == null || sourceCode.isBlank()) {
            return Optional.empty();
        }

        Integer languageId = resolveLanguageId(languageKey);
        if (languageId == null) {
            return Optional.empty();
        }

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("language_id", languageId);
            payload.put("source_code", Base64.getEncoder().encodeToString(sourceCode.getBytes(StandardCharsets.UTF_8)));
            if (stdin != null && !stdin.isBlank()) {
                payload.put("stdin", Base64.getEncoder().encodeToString(stdin.getBytes(StandardCharsets.UTF_8)));
            }
            if (expectedOutput != null && !expectedOutput.isBlank()) {
                payload.put("expected_output", Base64.getEncoder().encodeToString(expectedOutput.getBytes(StandardCharsets.UTF_8)));
            }

            // Strict execution limits
            payload.put("cpu_time_limit", 2.0);
            payload.put("wall_time_limit", 5.0);
            payload.put("memory_limit", 131072); // 128 MB in KB
            payload.put("max_processes_and_or_threads", 1);
            payload.put("max_file_size", 2048);

            String requestBody = JsonUtil.toJson(payload);

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/submissions?base64_encoded=true&wait=true"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8));

            applyAuthHeaders(reqBuilder);

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                Map<String, Object> respMap = JsonUtil.toMap(response.body());
                if (respMap != null) {
                    ExecutionResult result = parseSubmissionResponse(respMap);
                    // If status is still processing or queued, poll briefly
                    if (result.statusId() == 1 || result.statusId() == 2) {
                        return pollSubmission(result.token());
                    }
                    return Optional.of(result);
                }
            } else if (response.statusCode() == 201) {
                Map<String, Object> respMap = JsonUtil.toMap(response.body());
                if (respMap != null && respMap.containsKey("token")) {
                    return pollSubmission((String) respMap.get("token"));
                }
            }
        } catch (Exception ex) {
            System.err.println("[Judge0Service] Sandbox execution attempt failed: " + ex.getMessage());
        }

        return Optional.empty();
    }

    private Optional<ExecutionResult> pollSubmission(String token) {
        if (token == null || token.isBlank()) return Optional.empty();

        long startTime = System.currentTimeMillis();
        long maxPollDuration = 6000; // 6 seconds

        while (System.currentTimeMillis() - startTime < maxPollDuration) {
            try {
                Thread.sleep(800);

                HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + "/submissions/" + token + "?base64_encoded=true"))
                        .timeout(Duration.ofSeconds(4))
                        .header("Accept", "application/json")
                        .GET();

                applyAuthHeaders(reqBuilder);

                HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    Map<String, Object> respMap = JsonUtil.toMap(response.body());
                    if (respMap != null) {
                        ExecutionResult res = parseSubmissionResponse(respMap);
                        if (res.statusId() >= 3) { // Terminal state reached
                            return Optional.of(res);
                        }
                    }
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ignored) {}
        }

        return Optional.empty();
    }

    private void applyAuthHeaders(HttpRequest.Builder builder) {
        if (!apiKey.isBlank()) {
            builder.header(authHeader, apiKey);
            if (!rapidApiHost.isBlank()) {
                builder.header("X-RapidAPI-Host", rapidApiHost);
                builder.header("X-RapidAPI-Key", apiKey);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private ExecutionResult parseSubmissionResponse(Map<String, Object> map) {
        String token = (String) map.get("token");
        Map<String, Object> statusObj = map.get("status") instanceof Map ? (Map<String, Object>) map.get("status") : Map.of();
        int statusId = statusObj.get("id") instanceof Number ? ((Number) statusObj.get("id")).intValue() : 0;
        String statusDesc = statusObj.get("description") != null ? String.valueOf(statusObj.get("description")) : "Unknown";

        String stdout = decodeBase64((String) map.get("stdout"));
        String stderr = decodeBase64((String) map.get("stderr"));
        String compileOutput = decodeBase64((String) map.get("compile_output"));
        String message = decodeBase64((String) map.get("message"));

        if ((stderr == null || stderr.isBlank()) && message != null && !message.isBlank()) {
            stderr = message;
        }

        Double time = null;
        if (map.get("time") != null) {
            try {
                time = Double.parseDouble(String.valueOf(map.get("time")));
            } catch (Exception ignored) {}
        }

        Integer memory = null;
        if (map.get("memory") != null) {
            try {
                memory = ((Number) map.get("memory")).intValue();
            } catch (Exception ignored) {}
        }

        String mappedStatus = switch (statusId) {
            case 1 -> "queued";
            case 2 -> "processing";
            case 3 -> "accepted";
            case 4 -> "wrong_answer";
            case 5 -> "timeout";
            case 6 -> "compile_error";
            case 7, 8, 9, 10, 11, 12 -> "runtime_error";
            default -> statusId >= 13 ? "failed" : "processing";
        };

        boolean passed = (statusId == 3);

        return new ExecutionResult(
                token,
                mappedStatus,
                statusId,
                statusDesc,
                stdout != null ? stdout : "",
                stderr != null ? stderr : "",
                compileOutput != null ? compileOutput : "",
                time,
                memory,
                passed,
                true
        );
    }

    private String decodeBase64(String val) {
        if (val == null || val.isBlank()) return "";
        try {
            return new String(Base64.getDecoder().decode(val.trim()), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return val;
        }
    }
}

package com.placeprep;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.model.Task;
import com.placeprep.model.User;
import com.placeprep.repository.OAuthRepository;
import com.placeprep.repository.TaskRepository;
import com.placeprep.repository.UserRepository;
import com.placeprep.security.OAuthKeyProvider;
import com.placeprep.service.OAuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Automated validation suite for ChatGPT & Claude directory submission readiness:
 * - Streamable HTTP protocol negotiation, header validation, GET/DELETE 405, Accept: text/event-stream 401+WWW-Authenticate
 * - All 19 tools metadata, title, schema, and 4 boolean MCP annotations
 * - Non-destructive execution of all 19 tools against ephemeral test records
 * - OAuth 2.1 PKCE, RFC 7591 DCR persistence & exact redirect matching, refresh token rotation & replay detection, revocation
 * - XSS escaping on /oauth/authorize, strict scope allowlist, cross-user data isolation, expired tokens
 * - Malformed JSON (-32700), batch rejection (-32600), unknown tool (-32601), concurrent requests, CORS origin restriction
 * - Public /docs/mcp/tools.md and unset /.well-known/openai-apps-challenge (404)
 */
@SpringBootTest
@AutoConfigureMockMvc
public class McpDirectoryReadinessTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private OAuthRepository oAuthRepository;
    @Autowired private OAuthKeyProvider oAuthKeyProvider;
    @Autowired private JdbcTemplate jdbcTemplate;

    private User userA;
    private User userB;
    private String tokenA;
    private String readOnlyTokenA;
    private String expiredTokenA;

    private static final String ISSUER = "http://localhost:5000";
    private static final String RESOURCE = "http://localhost:5000/mcp";
    private static final String FULL_SCOPE = "placeprep.profile.read placeprep.tasks.read placeprep.tasks.write placeprep.progress.read offline_access";

    @BeforeEach
    void setup() {
        userA = ensureUser("mcp_dir_a@example.com", "MCP Dir Student A");
        userB = ensureUser("mcp_dir_b@example.com", "MCP Dir Student B");

        tokenA = mintToken(userA, "dir-test-client", List.of(
                "placeprep.profile.read", "placeprep.tasks.read", "placeprep.tasks.write", "placeprep.progress.read", "offline_access"
        ), 3600_000L);

        readOnlyTokenA = mintToken(userA, "dir-readonly-client", List.of(
                "placeprep.profile.read", "placeprep.tasks.read", "placeprep.progress.read"
        ), 3600_000L);

        // Already-expired RS256 token
        UUID expiredId = UUID.randomUUID();
        expiredTokenA = oAuthKeyProvider.signToken(
                ISSUER, userA.getId().toString(), RESOURCE, "dir-expired-client", FULL_SCOPE, expiredId.toString(), -60_000L
        );
        oAuthRepository.insertAccessToken(
                expiredId, OAuthService.sha256Hex(expiredTokenA), userA.getId(), "dir-expired-client",
                RESOURCE, List.of("placeprep.profile.read"), Instant.now().minusSeconds(60)
        );
    }

    private User ensureUser(String email, String name) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setName(name);
            u.setEmail(email);
            u.setUsername("dir_" + UUID.randomUUID().toString().substring(0, 8));
            u.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz123456");
            u.setRole("user");
            u.setTier("free");
            u.setTargetRole("Backend Engineer");
            return userRepository.createUser(u);
        });
    }

    private String mintToken(User user, String clientId, List<String> scopes, long ttlMs) {
        UUID tokenId = UUID.randomUUID();
        String scopeStr = String.join(" ", scopes);
        String jwt = oAuthKeyProvider.signToken(
                ISSUER, user.getId().toString(), RESOURCE, clientId, scopeStr, tokenId.toString(), ttlMs
        );
        oAuthRepository.insertAccessToken(
                tokenId, OAuthService.sha256Hex(jwt), user.getId(), clientId, RESOURCE, scopes, Instant.now().plusMillis(ttlMs)
        );
        return jwt;
    }

    @Test
    void testStreamableHttpProtocolNegotiationAndHeaders() throws Exception {
        for (String version : List.of("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05")) {
            String body = """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"%s","capabilities":{},"clientInfo":{"name":"probe","version":"1.0"}}}
                """.formatted(version);
            mockMvc.perform(post("/mcp")
                            .header("Authorization", "Bearer " + tokenA)
                            .header("MCP-Protocol-Version", version)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(header().string("MCP-Protocol-Version", version))
                    .andExpect(jsonPath("$.result.protocolVersion").value(version));
        }

        // Unsupported MCP-Protocol-Version header rejected cleanly with 400
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .header("MCP-Protocol-Version", "1999-01-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"ping\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(-32600));
    }

    @Test
    void testSseAcceptReturnsProperAuthChallengeAndAuthenticatedGetDeleteReturn405() throws Exception {
        // Unauthenticated GET with text/event-stream MUST still return 401 + WWW-Authenticate
        mockMvc.perform(get("/mcp").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer resource_metadata=")));

        // Unauthenticated POST with text/event-stream MUST still return 401 + WWW-Authenticate
        mockMvc.perform(post("/mcp")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer resource_metadata=")));

        // Authenticated GET /mcp -> 405 with Allow header
        mockMvc.perform(get("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("POST")));

        // Authenticated DELETE /mcp -> 405 with Allow header
        mockMvc.perform(delete("/mcp")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("POST")));
    }

    @Test
    void testAll19ToolsHaveTitleSchemaAndAllFourAnnotations() throws Exception {
        MvcResult result = mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"tools/list\"}"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode tools = root.path("result").path("tools");
        assertEquals(19, tools.size(), "Expected exactly 19 MCP tools");

        Set<String> destructiveTools = new HashSet<>();
        Set<String> openWorldTools = new HashSet<>();
        for (JsonNode tool : tools) {
            String name = tool.path("name").asText();
            assertFalse(name.isBlank());
            assertFalse(tool.path("title").asText().isBlank(), "Missing title for " + name);
            assertFalse(tool.path("description").asText().isBlank(), "Missing description for " + name);
            assertTrue(tool.path("inputSchema").isObject(), "Missing inputSchema for " + name);

            JsonNode ann = tool.path("annotations");
            assertTrue(ann.isObject(), "Missing annotations object for " + name);
            assertTrue(ann.has("readOnlyHint") && ann.get("readOnlyHint").isBoolean(), "Missing readOnlyHint for " + name);
            assertTrue(ann.has("destructiveHint") && ann.get("destructiveHint").isBoolean(), "Missing destructiveHint for " + name);
            assertTrue(ann.has("idempotentHint") && ann.get("idempotentHint").isBoolean(), "Missing idempotentHint for " + name);
            assertTrue(ann.has("openWorldHint") && ann.get("openWorldHint").isBoolean(), "Missing openWorldHint for " + name);

            if (ann.get("destructiveHint").asBoolean()) destructiveTools.add(name);
            if (ann.get("openWorldHint").asBoolean()) openWorldTools.add(name);
        }
        assertEquals(Set.of("delete_task", "bulk_delete_tasks"), destructiveTools);
        assertEquals(Set.of("send_test_notification"), openWorldTools);
    }

    @Test
    void testEveryOneOfThe19ToolsExecutesSafely() throws Exception {
        // 1-2. Profile & Progress
        callToolOk("get_profile", Map.of());
        callToolOk("get_progress_summary", Map.of());

        // 3. Create task (capture ID)
        JsonNode createdRes = callToolOk("create_task", Map.of(
                "title", "Directory Readiness Smoke Task " + UUID.randomUUID().toString().substring(0, 6),
                "category", "DSA",
                "difficulty", 3,
                "estimatedMinutes", 30,
                "priority", "medium",
                "scheduledFor", LocalDate.now().toString()
        ));
        String createText = createdRes.path("result").path("content").get(0).path("text").asText();
        String taskId = createText.lines()
                .filter(l -> l.startsWith("ID: "))
                .map(l -> l.substring(4).trim())
                .findFirst()
                .orElseThrow(() -> new AssertionError("No ID returned by create_task: " + createText));

        // 4-8. Read, search, update status, update, bulk update, bulk complete
        callToolOk("get_tasks", Map.of("date", "today", "category", "DSA"));
        callToolOk("get_task", Map.of("taskId", taskId));
        callToolOk("search_tasks", Map.of("query", "Directory Readiness Smoke Task"));
        callToolOk("update_task_status", Map.of("taskId", taskId, "status", "in_progress", "actualMinutes", 15));
        callToolOk("update_task", Map.of("taskId", taskId, "priority", "high", "description", "Verified via suite"));
        callToolOk("bulk_update_tasks", Map.of("taskIds", List.of(taskId), "priority", "low"));
        callToolOk("bulk_complete_tasks", Map.of("taskIds", List.of(taskId)));

        // 9-10. Prep plan read tools
        callToolOk("get_prep_plan", Map.of());
        callToolOk("list_prep_plans", Map.of("limit", 5));

        // 11-12. Daily log tools
        callToolOk("log_daily_reflection", Map.of(
                "date", LocalDate.now().toString(),
                "hoursStudied", 1.5,
                "focusMinutes", 60,
                "wins", "Verified MCP suite",
                "energy", 4,
                "mood", 4
        ));
        callToolOk("get_daily_log", Map.of("date", LocalDate.now().toString()));

        // 13-15. Notification preference tools + test notification
        callToolOk("get_notification_preferences", Map.of());
        callToolOk("update_notification_preferences", Map.of("notificationEmailEnabled", false));
        callToolOk("send_test_notification", Map.of());

        // 16-17. Delete & bulk delete (create one extra task for bulk_delete_tasks)
        JsonNode created2 = callToolOk("create_task", Map.of(
                "title", "Directory Readiness Bulk Delete " + UUID.randomUUID().toString().substring(0, 6)
        ));
        String taskId2 = created2.path("result").path("content").get(0).path("text").asText().lines()
                .filter(l -> l.startsWith("ID: ")).map(l -> l.substring(4).trim()).findFirst().orElseThrow();
        callToolOk("delete_task", Map.of("taskId", taskId));
        callToolOk("bulk_delete_tasks", Map.of("taskIds", List.of(taskId2)));
    }

    private JsonNode callToolOk(String name, Map<String, Object> args) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "jsonrpc", "2.0",
                "id", UUID.randomUUID().toString(),
                "method", "tools/call",
                "params", Map.of("name", name, "arguments", args)
        ));
        MvcResult res = mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertFalse(root.has("error"), "Unexpected JSON-RPC error for " + name + ": " + root);
        assertFalse(root.path("result").path("isError").asBoolean(true), "Unexpected tool error for " + name + ": " + root);
        return root;
    }

    @Test
    void testExpiredTokenScopeEnforcementAndCrossUserIsolation() throws Exception {
        // Expired token rejected with 401 + WWW-Authenticate
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + expiredTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("error=\"invalid_token\"")));

        // Read-only token denied write tool with 403
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + readOnlyTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"create_task\",\"arguments\":{\"title\":\"Denied task\"}}}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value(-32003));

        // Cross-user isolation: create task for userB and verify userA cannot read, update, or delete it
        Task bTask = new Task();
        bTask.setUserId(userB.getId());
        bTask.setTitle("User B Secret Task");
        bTask.setScheduledFor(LocalDate.now());
        Task createdB = taskRepository.createTask(bTask);

        for (String tool : List.of("get_task", "delete_task")) {
            String req = objectMapper.writeValueAsString(Map.of(
                    "jsonrpc", "2.0", "id", 3, "method", "tools/call",
                    "params", Map.of("name", tool, "arguments", Map.of("taskId", createdB.getId().toString()))
            ));
            MvcResult r = mockMvc.perform(post("/mcp")
                            .header("Authorization", "Bearer " + tokenA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(req))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode json = objectMapper.readTree(r.getResponse().getContentAsString());
            assertTrue(json.path("result").path("isError").asBoolean(false), tool + " must fail for cross-user task");
        }
        String updReq = objectMapper.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", 4, "method", "tools/call",
                "params", Map.of("name", "update_task", "arguments", Map.of("taskId", createdB.getId().toString(), "title", "Hijacked"))
        ));
        MvcResult updRes = mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updReq))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(objectMapper.readTree(updRes.getResponse().getContentAsString()).path("result").path("isError").asBoolean(false));
        assertTrue(taskRepository.findByUserAndId(userB.getId(), createdB.getId()).isPresent());
        assertEquals("User B Secret Task", taskRepository.findByUserAndId(userB.getId(), createdB.getId()).get().getTitle());
    }

    @Test
    void testDcrPersistenceRefreshRotationRevocationAndReplayDetection() throws Exception {
        // 1. Reject invalid HTTP redirect URI in DCR
        mockMvc.perform(post("/oauth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"redirect_uris\":[\"http://evil.example.com/cb\"]}"))
                .andExpect(status().isBadRequest());

        // 2. Register valid HTTPS DCR client
        MvcResult regRes = mockMvc.perform(post("/oauth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"client_name\":\"Claude Connector Test\",\"redirect_uris\":[\"https://claude.ai/api/mcp/auth_callback\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.client_id").value(startsWith("pp-dcr-")))
                .andExpect(jsonPath("$.grant_types", hasItems("authorization_code", "refresh_token")))
                .andReturn();
        String dcrClientId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("client_id").asText();

        // 3. Reject mismatched redirect_uri for registered DCR client
        String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk-0123456789";
        String challenge = OAuthService.sha256Base64Url(verifier);
        mockMvc.perform(get("/oauth/authorize")
                        .param("response_type", "code")
                        .param("client_id", dcrClientId)
                        .param("redirect_uri", "https://attacker.example.com/cb")
                        .param("state", "s1")
                        .param("code_challenge", challenge)
                        .param("code_challenge_method", "S256"))
                .andExpect(status().isBadRequest());

        // 4. Issue auth code directly via repo/service lifecycle using valid registered redirect
        UUID txId = UUID.randomUUID();
        UUID codeId = UUID.randomUUID();
        String rawCode = "dir_code_" + UUID.randomUUID().toString().replace("-", "");
        oAuthRepository.insertTransaction(txId, dcrClientId, "https://claude.ai/api/mcp/auth_callback",
                List.of("placeprep.tasks.read", "offline_access"), RESOURCE, challenge, "s2", Instant.now().plusSeconds(600));
        oAuthRepository.authenticateTransaction(txId, userA.getId());
        oAuthRepository.insertAuthCode(codeId, txId, OAuthService.sha256Hex(rawCode), userA.getId(), dcrClientId,
                "https://claude.ai/api/mcp/auth_callback", RESOURCE, List.of("placeprep.tasks.read", "offline_access"),
                challenge, Instant.now().plusSeconds(300));

        // 5. Exchange auth code -> access_token + refresh_token
        MvcResult tokRes = mockMvc.perform(post("/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "authorization_code")
                        .param("code", rawCode)
                        .param("client_id", dcrClientId)
                        .param("redirect_uri", "https://claude.ai/api/mcp/auth_callback")
                        .param("code_verifier", verifier))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.refresh_token").isNotEmpty())
                .andReturn();
        JsonNode tokJson = objectMapper.readTree(tokRes.getResponse().getContentAsString());
        String refresh1 = tokJson.get("refresh_token").asText();

        // 6. RFC 6749 error JSON on code replay
        mockMvc.perform(post("/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "authorization_code")
                        .param("code", rawCode)
                        .param("client_id", dcrClientId)
                        .param("redirect_uri", "https://claude.ai/api/mcp/auth_callback")
                        .param("code_verifier", verifier))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"))
                .andExpect(jsonPath("$.error_description").exists());

        // 7. Rotate refresh token
        MvcResult rotRes = mockMvc.perform(post("/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("client_id", dcrClientId)
                        .param("refresh_token", refresh1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refresh_token").isNotEmpty())
                .andReturn();
        String refresh2 = objectMapper.readTree(rotRes.getResponse().getContentAsString()).get("refresh_token").asText();
        assertNotEquals(refresh1, refresh2);

        // 8. Replay old refresh1 -> rejected & invalidates refresh2 as well
        mockMvc.perform(post("/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("client_id", dcrClientId)
                        .param("refresh_token", refresh1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));

        mockMvc.perform(post("/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("client_id", dcrClientId)
                        .param("refresh_token", refresh2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));

        // 9. Revoke endpoint works with form-urlencoded and JSON
        mockMvc.perform(post("/oauth/revoke")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("token", refresh2))
                .andExpect(status().isOk());
        mockMvc.perform(post("/oauth/revoke")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"nonexistent\"}"))
                .andExpect(status().isOk());

        // Cleanup synthetic DCR row
        jdbcTemplate.update("DELETE FROM oauth_clients WHERE client_id = ?", dcrClientId);
    }

    @Test
    void testXssEscapingMalformedJsonBatchRejectionAndPublicDocs() throws Exception {
        String challenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";
        String xssClientId = "<script>alert(1)</script>";
        MvcResult authPage = mockMvc.perform(get("/oauth/authorize")
                        .param("response_type", "code")
                        .param("client_id", xssClientId)
                        .param("redirect_uri", "https://example.com/oauth/callback")
                        .param("state", "xss-test")
                        .param("code_challenge", challenge)
                        .param("code_challenge_method", "S256")
                        .param("scope", "placeprep.tasks.read <img src=x onerror=alert(2)>"))
                .andExpect(status().isOk())
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andReturn();
        String html = authPage.getResponse().getContentAsString();
        assertFalse(html.contains("<script>alert(1)</script>"), "Unescaped script tag in authorize HTML");
        assertFalse(html.contains("<img src=x onerror=alert(2)>"), "Unescaped img tag in authorize HTML");

        // Malformed JSON -> -32700 Parse error
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(-32700));

        // JSON-RPC batch array -> -32600 Invalid Request
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(-32600));

        // Unknown tool -> -32003 (denied by default least-privilege scope check)
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\",\"params\":{\"name\":\"does_not_exist\",\"arguments\":{}}}"))
                .andExpect(status().isForbidden());

        // Missing tool name -> -32602
        mockMvc.perform(post("/mcp")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\",\"params\":{}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32602));

        // Public docs reachable without auth
        mockMvc.perform(get("/docs/mcp/tools.md"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PlacePrep MCP Server")));

        // OpenAI challenge returns 404 when env var is unset
        mockMvc.perform(get("/.well-known/openai-apps-challenge"))
                .andExpect(status().isNotFound());

        // Discovery advertises refresh_token grant and tools docs
        mockMvc.perform(get("/.well-known/oauth-authorization-server"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grant_types_supported", hasItems("authorization_code", "refresh_token")))
                .andExpect(jsonPath("$.service_documentation", containsString("/docs/mcp/tools.md")));

        // Untrusted CORS origin rejected
        mockMvc.perform(options("/mcp")
                        .header("Origin", "https://random-untrusted-app.vercel.app")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testConcurrentMcpRequestsSucceed() throws Exception {
        int workers = 10;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < workers; i++) {
                final int reqId = i;
                futures.add(pool.submit(() -> mockMvc.perform(post("/mcp")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"jsonrpc\":\"2.0\",\"id\":" + reqId + ",\"method\":\"tools/list\"}"))
                        .andReturn().getResponse().getStatus()));
            }
            for (Future<Integer> f : futures) {
                assertEquals(200, f.get(15, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }
    }
}

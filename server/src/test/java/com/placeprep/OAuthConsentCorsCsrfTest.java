package com.placeprep;

import com.placeprep.model.User;
import com.placeprep.repository.OAuthRepository;
import com.placeprep.repository.UserRepository;
import com.placeprep.security.JwtTokenProvider;
import com.placeprep.service.OAuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Regression suite for Claude opaque-origin (Origin: null) top-level OAuth consent form POSTs:
 * - Normal allowed-origin consent submission
 * - Claude-style opaque-origin top-level form navigation (approve, reject, full PKCE exchange)
 * - Rejection of unauthorized cross-origin, iframe, fetch/CORS, and non-consent Origin: null requests
 * - Mandatory transaction-bound CSRF token verification (missing, wrong, cookie mismatch, replay, legacy null hash)
 * - Authorize page emits csrf_token in both main and Google Sign-In forms + Referrer-Policy: same-origin
 */
@SpringBootTest
@AutoConfigureMockMvc
public class OAuthConsentCorsCsrfTest {

    private static final String CLAUDE_REDIRECT = "https://claude.ai/api/mcp/auth_callback";
    private static final String PKCE_VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk-0123456789";
    private static final String PKCE_CHALLENGE = OAuthService.sha256Base64Url(PKCE_VERIFIER);

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private OAuthRepository oAuthRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private User testUser;
    private String sessionJwt;

    @BeforeEach
    void setup() {
        testUser = userRepository.findByEmail("claude_consent_test@example.com").orElseGet(() -> {
            User u = new User();
            u.setName("Claude Consent Tester");
            u.setEmail("claude_consent_test@example.com");
            u.setUsername("claude_ct_" + UUID.randomUUID().toString().substring(0, 8));
            u.setPasswordHash("$2a$10$abcdefghijklmnopqrstuvwxyz123456");
            u.setRole("user");
            u.setTier("free");
            return userRepository.createUser(u);
        });
        sessionJwt = jwtTokenProvider.generateToken(testUser);
    }

    private record StartedTx(String txId, String csrfToken, Cookie csrfCookie, String html) {}

    private StartedTx startAuthorizeFlow(String clientId, String state) throws Exception {
        MvcResult res = mockMvc.perform(get("/oauth/authorize")
                        .param("response_type", "code")
                        .param("client_id", clientId)
                        .param("redirect_uri", CLAUDE_REDIRECT)
                        .param("state", state)
                        .param("code_challenge", PKCE_CHALLENGE)
                        .param("code_challenge_method", "S256")
                        .param("scope", "placeprep.profile.read placeprep.tasks.read offline_access"))
                .andExpect(status().isOk())
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Set-Cookie", containsString("pp_oauth_csrf=")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Lax")))
                .andReturn();

        String html = res.getResponse().getContentAsString();
        String txId = extractHiddenInput(html, "transaction_id");
        String csrfToken = extractHiddenInput(html, "csrf_token");
        assertNotNull(txId);
        assertNotNull(csrfToken);
        assertFalse(csrfToken.isBlank());

        // Verify both main form and Google Sign-In hidden form include csrf_token
        int occurrences = html.split(Pattern.quote("name=\"csrf_token\" value=\"" + csrfToken + "\""), -1).length - 1;
        assertEquals(2, occurrences, "Both #google-consent-form and #auth-form must include transaction csrf_token");

        Cookie cookie = res.getResponse().getCookie("pp_oauth_csrf");
        assertNotNull(cookie);
        return new StartedTx(txId, csrfToken, cookie, html);
    }

    private String extractHiddenInput(String html, String name) {
        Pattern p = Pattern.compile("name=\"" + Pattern.quote(name) + "\"\\s+value=\"([^\"]+)\"");
        Matcher m = p.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    @Test
    void testNormalAllowedOriginConsentSubmissionSucceeds() throws Exception {
        StartedTx tx = startAuthorizeFlow("claude-allowed-origin", "state-allowed-1");

        MvcResult res = mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "https://placeprep-nine.vercel.app")
                        .cookie(tx.csrfCookie())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", startsWith(CLAUDE_REDIRECT + "?code=")))
                .andExpect(header().string("Location", containsString("state=state-allowed-1")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")))
                .andReturn();

        assertNotNull(res.getResponse().getHeader("Location"));
    }

    @Test
    void testClaudeOpaqueOriginTopLevelFormSubmissionAndPkceExchange() throws Exception {
        StartedTx tx = startAuthorizeFlow("claude-opaque-origin", "state-claude-42");

        // Simulate Claude embedded OAuth browser: Origin: null, Sec-Fetch-Mode: navigate, Sec-Fetch-Dest: document, no cookie
        MvcResult consentRes = mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isFound())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Location", startsWith(CLAUDE_REDIRECT + "?code=")))
                .andExpect(header().string("Location", containsString("state=state-claude-42")))
                .andReturn();

        String location = consentRes.getResponse().getHeader("Location");
        assertNotNull(location);
        String query = URI.create(location).getRawQuery();
        String code = null;
        for (String pair : query.split("&")) {
            if (pair.startsWith("code=")) {
                code = URLDecoder.decode(pair.substring(5), StandardCharsets.UTF_8);
            }
        }
        assertNotNull(code);

        // Complete OAuth 2.1 Authorization Code + PKCE S256 token exchange
        mockMvc.perform(post("/oauth/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "authorization_code")
                        .param("code", code)
                        .param("client_id", "claude-opaque-origin")
                        .param("redirect_uri", CLAUDE_REDIRECT)
                        .param("code_verifier", PKCE_VERIFIER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.refresh_token").isNotEmpty());

        // Also verify Decline/Reject works under opaque origin with valid CSRF token
        StartedTx rejectTx = startAuthorizeFlow("claude-opaque-reject", "state-reject-9");
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", rejectTx.txId())
                        .param("csrf_token", rejectTx.csrfToken())
                        .param("decision", "reject"))
                .andExpect(status().isFound())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                .andExpect(header().string("Location", containsString("error=access_denied")))
                .andExpect(header().string("Location", containsString("state=state-reject-9")));
    }

    @Test
    void testRejectsUnauthorizedCrossOriginAndNonNavigateRequests() throws Exception {
        StartedTx tx = startAuthorizeFlow("claude-cors-check", "state-cors-1");

        // 1. Unauthorized external Origin on /oauth/consent -> 403 Invalid CORS request
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "https://evil.example.com")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));

        // 2. Origin: null with JS fetch (Sec-Fetch-Mode: cors) on /oauth/consent -> 403 Invalid CORS request
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "cors")
                        .header("Sec-Fetch-Dest", "empty")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));

        // 3. Origin: null inside sandboxed iframe (Sec-Fetch-Dest: iframe) on /oauth/consent -> 403 Invalid CORS request
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "iframe")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));

        // 4. Origin: null remains strictly rejected on /mcp, /api/mcp, /oauth/token, and API endpoints
        mockMvc.perform(post("/mcp")
                        .header("Origin", "null")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));

        mockMvc.perform(post("/api/mcp")
                        .header("Origin", "null")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));

        mockMvc.perform(post("/oauth/token")
                        .header("Origin", "null")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "authorization_code"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));

        mockMvc.perform(get("/api/tasks")
                        .header("Origin", "null"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid CORS request")));
    }

    @Test
    void testRejectsMissingWrongMismatchedAndReplayedConsentCsrfToken() throws Exception {
        StartedTx tx = startAuthorizeFlow("claude-csrf-check", "state-csrf-1");

        // 1. Missing csrf_token (even with Claude opaque-origin navigate headers) -> 403
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid Security Token")));

        // 2. Wrong csrf_token -> 403
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", "forged-csrf-token")
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid Security Token")));

        // 3. Valid form csrf_token paired with mismatched pp_oauth_csrf cookie -> 403
        mockMvc.perform(post("/oauth/consent")
                        .cookie(new Cookie("pp_oauth_csrf", "different-browser-cookie"))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Invalid Security Token")));

        // 4. Unknown transaction_id -> 400
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", UUID.randomUUID().toString())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isBadRequest());

        // 5. Valid approval succeeds once, then replay fails with 400
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isFound());

        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", tx.txId())
                        .param("csrf_token", tx.csrfToken())
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Authorization Already Completed")));

        // 6. Legacy transaction without csrf_token_hash fails closed with 403
        UUID legacyTxId = UUID.randomUUID();
        oAuthRepository.insertTransaction(
                legacyTxId, "legacy-client", CLAUDE_REDIRECT,
                List.of("placeprep.tasks.read"), "http://localhost:5000/mcp",
                PKCE_CHALLENGE, "legacy-state", Instant.now().plusSeconds(600)
        );
        mockMvc.perform(post("/oauth/consent")
                        .header("Origin", "null")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Dest", "document")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("transaction_id", legacyTxId.toString())
                        .param("csrf_token", "anything")
                        .param("decision", "approve")
                        .param("session_token", sessionJwt))
                .andExpect(status().isForbidden());
    }
}

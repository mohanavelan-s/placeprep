package com.placeprep.controller;

import com.placeprep.dto.AuthResponse;
import com.placeprep.dto.LoginRequest;
import com.placeprep.model.User;
import com.placeprep.repository.OAuthRepository;
import com.placeprep.service.AuthService;
import com.placeprep.service.OAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
public class OAuthController {

    private final OAuthService oAuthService;
    private final AuthService authService;

    @Value("${placeprep.auth.google-client-id:142236988060-7stjhr2uo0nj92h94b5bds92t2qlqakp.apps.googleusercontent.com}")
    private String googleClientId;

    @Value("${placeprep.openai.apps-challenge-token:}")
    private String openAiAppsChallengeToken;

    private static final String OAUTH_CSRF_COOKIE_NAME = "pp_oauth_csrf";

    private static String extractCookie(HttpServletRequest req, String name) {
        if (req.getCookies() == null) return null;
        for (jakarta.servlet.http.Cookie c : req.getCookies()) {
            if (name.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }

    private static String buildCsrfCookieHeader(HttpServletRequest req, String value, int maxAgeSeconds) {
        String proto = req.getHeader("X-Forwarded-Proto");
        boolean isHttps = req.isSecure() || (proto != null && proto.toLowerCase(Locale.ROOT).startsWith("https"));
        StringBuilder sb = new StringBuilder();
        sb.append(OAUTH_CSRF_COOKIE_NAME).append("=").append(value)
                .append("; Path=/oauth/consent; Max-Age=").append(maxAgeSeconds)
                .append("; HttpOnly; SameSite=Lax");
        if (isHttps) {
            sb.append("; Secure");
        }
        return sb.toString();
    }

    private static String escapeHtml(String value) {
        if (value == null) return "";
        return HtmlUtils.htmlEscape(value, "UTF-8");
    }

    @GetMapping(value = "/.well-known/openai-apps-challenge", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getOpenAiAppsChallenge() {
        if (openAiAppsChallengeToken == null || openAiAppsChallengeToken.isBlank()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header("Cache-Control", "no-store")
                .body(openAiAppsChallengeToken.trim());
    }

    public OAuthController(OAuthService oAuthService, AuthService authService) {
        this.oAuthService = oAuthService;
        this.authService = authService;
    }

    @GetMapping(value = {"/.well-known/oauth-protected-resource", "/.well-known/oauth-protected-resource/mcp"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> getProtectedResourceMetadata(HttpServletRequest req) {
        String resource = oAuthService.getResource(req);
        String issuer = oAuthService.getIssuer(req);
        String baseUrl = oAuthService.getPublicBaseUrl(req);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resource", resource);
        map.put("authorization_servers", List.of(issuer));
        map.put("bearer_methods_supported", List.of("header"));
        map.put("scopes_supported", oAuthService.getSupportedScopes());
        map.put("resource_documentation", baseUrl + "/docs/mcp/tools.md");
        map.put("logo_uri", baseUrl + "/logo.png");
        map.put("logo_svg", baseUrl + "/logo.svg");
        return map;
    }

    @GetMapping(value = {"/.well-known/oauth-authorization-server", "/.well-known/openid-configuration"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> getAuthorizationServerMetadata(HttpServletRequest req) {
        String issuer = oAuthService.getIssuer(req);
        String baseUrl = oAuthService.getPublicBaseUrl(req);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("issuer", issuer);
        map.put("authorization_endpoint", issuer + "/oauth/authorize");
        map.put("token_endpoint", issuer + "/oauth/token");
        map.put("revocation_endpoint", issuer + "/oauth/revoke");
        map.put("jwks_uri", issuer + "/oauth/jwks");
        map.put("response_types_supported", List.of("code"));
        map.put("grant_types_supported", List.of("authorization_code", "refresh_token"));
        map.put("code_challenge_methods_supported", List.of("S256"));
        map.put("token_endpoint_auth_methods_supported", List.of("none"));
        map.put("revocation_endpoint_auth_methods_supported", List.of("none"));
        map.put("scopes_supported", oAuthService.getSupportedScopes());
        map.put("registration_endpoint", issuer + "/oauth/register");
        map.put("logo_uri", baseUrl + "/logo.png");
        map.put("service_documentation", baseUrl + "/docs/mcp/tools.md");
        return map;
    }

    @GetMapping(value = {"/oauth/jwks", "/.well-known/jwks.json"}, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> getJwks() {
        return oAuthService.getJwks();
    }

    // Client metadata descriptor
    public static class ClientInfo {
        public final String name;
        public final String brand;
        public final String badge;
        public final String host;
        public final String iconSvg;

        public ClientInfo(String name, String brand, String badge, String host, String iconSvg) {
            this.name = name;
            this.brand = brand;
            this.badge = badge;
            this.host = host;
            this.iconSvg = iconSvg;
        }
    }

    // Scope metadata descriptor
    public static class ScopeItem {
        public final String rawScope;
        public final String titleKey;
        public final String defaultTitle;
        public final String descKey;
        public final String defaultDesc;
        public final String typeBadge; // "READ" or "WRITE"
        public final String badgeClass; // "badge-read" or "badge-write"
        public final String iconSvg;

        public ScopeItem(String rawScope, String titleKey, String defaultTitle, String descKey, String defaultDesc, String typeBadge, String badgeClass, String iconSvg) {
            this.rawScope = rawScope;
            this.titleKey = titleKey;
            this.defaultTitle = defaultTitle;
            this.descKey = descKey;
            this.defaultDesc = defaultDesc;
            this.typeBadge = typeBadge;
            this.badgeClass = badgeClass;
            this.iconSvg = iconSvg;
        }

        public ScopeItem(String rawScope, String titleKey, String defaultTitle, String descKey, String defaultDesc, String typeBadge, String badgeClass) {
            this(rawScope, titleKey, defaultTitle, descKey, defaultDesc, typeBadge, badgeClass,
                "WRITE".equalsIgnoreCase(typeBadge) ? SVG_WRITE_SCOPE : SVG_READ_SCOPE);
        }
    }

    private ClientInfo resolveClientInfo(String clientId, String redirectUri) {
        String cIdLower = clientId != null ? clientId.toLowerCase() : "";
        String uriLower = redirectUri != null ? redirectUri.toLowerCase() : "";
        String host = "";
        try {
            if (redirectUri != null && !redirectUri.isBlank()) {
                URI u = new URI(redirectUri);
                host = u.getHost();
                if (host == null || host.isBlank()) host = redirectUri;
            }
        } catch (Exception ignored) {
            host = redirectUri != null ? redirectUri : "";
        }

        if (cIdLower.contains("placeprep-mobile-app") || uriLower.startsWith("placeprep://")) {
            return new ClientInfo("PlacePrep Android App", "PlacePrep Mobile", "Verified Mobile App", "placeprep://mobile", SVG_DEV);
        } else if ("local-mcp-test".equalsIgnoreCase(clientId) || "placeprep-mcp".equalsIgnoreCase(clientId) || cIdLower.contains("mcp") || cIdLower.contains("connector")) {
            return new ClientInfo("PlacePrep MCP Connector", "PlacePrep MCP", "Verified MCP Connector", host.isEmpty() ? "127.0.0.1" : host, SVG_DEV);
        } else if (cIdLower.contains("chatgpt") || uriLower.contains("chatgpt.com") || uriLower.contains("openai.com")) {
            return new ClientInfo("ChatGPT", "OpenAI", "AI Assistant", host.isEmpty() ? "chatgpt.com" : host, SVG_CHATGPT);
        } else if (cIdLower.contains("claude") || uriLower.contains("claude.ai") || uriLower.contains("anthropic.com")) {
            return new ClientInfo("Claude", "Anthropic", "AI Assistant", host.isEmpty() ? "claude.ai" : host, SVG_CLAUDE);
        } else if (cIdLower.contains("cursor") || uriLower.contains("cursor.sh") || uriLower.contains("cursor.com")) {
            return new ClientInfo("Cursor", "Anysphere", "AI Code Editor", host.isEmpty() ? "cursor.com" : host, SVG_CURSOR);
        } else if (cIdLower.contains("postman") || uriLower.contains("pstmn.io")) {
            return new ClientInfo("Postman", "Postman, Inc.", "API Client", host.isEmpty() ? "pstmn.io" : host, SVG_POSTMAN);
        } else {
            Optional<OAuthRepository.OAuthClient> dcr = oAuthService.findRegisteredClient(clientId);
            String name = dcr.map(c -> c.clientName).filter(n -> n != null && !n.isBlank()).orElse(clientId);
            if (name != null && name.length() > 36 && name.contains("-")) {
                name = "PlacePrep MCP Connector";
            }
            String badge = dcr.isPresent() ? "Registered OAuth Client" : "External MCP Client";
            return new ClientInfo(name != null ? name : "PlacePrep MCP Connector", "PlacePrep MCP", badge, host.isEmpty() ? "mcp-service" : host, SVG_GENERIC);
        }
    }

    private User resolveAuthenticatedUser(HttpServletRequest req, String sessionToken) {
        Object attr = req.getAttribute("currentUser");
        if (attr instanceof User u) return u;

        if (sessionToken != null && !sessionToken.isBlank()) {
            User u = authService.getUserFromToken(sessionToken);
            if (u != null) return u;
        }

        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            User u = authService.getUserFromToken(authHeader.substring(7).trim());
            if (u != null) return u;
        }

        String tokenParam = req.getParameter("token");
        if (tokenParam != null && !tokenParam.isBlank()) {
            User u = authService.getUserFromToken(tokenParam.trim());
            if (u != null) return u;
        }

        if (req.getCookies() != null) {
            for (jakarta.servlet.http.Cookie c : req.getCookies()) {
                if ("placeprep_token".equals(c.getName()) || "token".equals(c.getName())) {
                    User u = authService.getUserFromToken(c.getValue());
                    if (u != null) return u;
                }
            }
        }
        return null;
    }

    private ScopeItem resolveScopeItem(String scope) {
        if ("placeprep.tasks.read".equals(scope)) {
            return new ScopeItem(scope, "scope_tasks_read_title", "Tasks", "scope_tasks_read_desc", "View your tasks, milestones, and daily schedule", "READ", "badge-read");
        } else if ("placeprep.tasks.write".equals(scope)) {
            return new ScopeItem(scope, "scope_tasks_write_title", "Task Management", "scope_tasks_write_desc", "Create, update, reschedule, and complete tasks", "WRITE", "badge-write");
        } else if ("placeprep.progress.read".equals(scope)) {
            return new ScopeItem(scope, "scope_progress_read_title", "Preparation Progress", "scope_progress_read_desc", "View readiness diagnostics, analytics, and consistency scores", "READ", "badge-read");
        } else if ("placeprep.profile.read".equals(scope)) {
            return new ScopeItem(scope, "scope_profile_read_title", "Account Profile", "scope_profile_read_desc", "View your profile information, target company tracks, and settings", "READ", "badge-read");
        } else if ("openid".equalsIgnoreCase(scope)) {
            return new ScopeItem(scope, "scope_openid_title", "OpenID Identity", "scope_openid_desc", "Authenticate your PlacePrep identity securely", "READ", "badge-read");
        } else if ("profile".equalsIgnoreCase(scope)) {
            return new ScopeItem(scope, "scope_profile_title", "User Profile", "scope_profile_desc", "Access your name, username, and profile details", "READ", "badge-read");
        } else if ("email".equalsIgnoreCase(scope)) {
            return new ScopeItem(scope, "scope_email_title", "Email Address", "scope_email_desc", "Access your registered email address", "READ", "badge-read");
        } else if ("placeprep:all".equalsIgnoreCase(scope) || "placeprep.all".equalsIgnoreCase(scope)) {
            return new ScopeItem(scope, "scope_all_title", "Full Workspace", "scope_all_desc", "Full access to PlacePrep preparation tools and progress", "WRITE", "badge-write");
        } else {
            boolean isWrite = scope.toLowerCase().contains("write");
            return new ScopeItem(scope, "scope_custom_title", scope, "scope_custom_desc", "Access PlacePrep resource for " + scope, isWrite ? "WRITE" : "READ", isWrite ? "badge-write" : "badge-read");
        }
    }

    @GetMapping(value = "/oauth/authorize", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> authorize(
            HttpServletRequest req,
            @RequestParam("response_type") String responseType,
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam("state") String state,
            @RequestParam("code_challenge") String codeChallenge,
            @RequestParam("code_challenge_method") String codeChallengeMethod,
            @RequestParam(value = "resource", required = false) String resource
    ) {
        OAuthRepository.Transaction tx = oAuthService.begin(
                req, responseType, clientId, redirectUri, state, codeChallenge, codeChallengeMethod, resource
        );

        ClientInfo client = resolveClientInfo(tx.clientId, tx.redirectUri);

        StringBuilder scopesHtml = new StringBuilder();
        int scopeCount = tx.scopes != null ? tx.scopes.size() : 0;
        if (tx.scopes != null) {
            for (String sc : tx.scopes) {
                ScopeItem item = resolveScopeItem(sc);
                String safeRawScope = escapeHtml(item.rawScope);
                String safeTitle = escapeHtml(item.defaultTitle);
                String safeDesc = escapeHtml(item.defaultDesc);
                String safeType = escapeHtml(item.typeBadge);
                scopesHtml.append(String.format("""
                    <div class="scope-card" data-scope="%s">
                      <div class="scope-row">
                        <div class="scope-title-group">
                          <div class="scope-left">
                            %s
                            <span class="scope-name" data-i18n="%s">%s</span>
                          </div>
                          <span class="scope-badge %s" data-i18n="%s">%s</span>
                        </div>
                        <div class="scope-desc" data-i18n="%s">%s</div>
                        <div class="scope-code">%s</div>
                      </div>
                    </div>
                    """,
                        safeRawScope,
                        item.iconSvg,
                        escapeHtml(item.titleKey), safeTitle,
                        escapeHtml(item.badgeClass), escapeHtml(item.typeBadge.toLowerCase() + "_badge"), safeType,
                        escapeHtml(item.descKey), safeDesc,
                        safeRawScope
                ));
            }
        }

        String sessionTokenParam = req.getParameter("session_token");
        User currentUser = resolveAuthenticatedUser(req, sessionTokenParam);
        boolean isAuthenticated = (currentUser != null);
        String userName = currentUser != null ? currentUser.getName() : "";
        String userEmail = currentUser != null ? currentUser.getEmail() : "";
        String userInitial = (currentUser != null && currentUser.getName() != null && !currentUser.getName().isBlank())
                ? currentUser.getName().substring(0, 1).toUpperCase() : "P";
        String effectiveSessionToken = sessionTokenParam != null ? sessionTokenParam : "";

        String template = getAuthorizeHtmlTemplate();
        String rendered = template
                .replace("{{TX_ID}}", escapeHtml(tx.id.toString()))
                .replace("{{CSRF_TOKEN}}", escapeHtml(tx.rawCsrfToken != null ? tx.rawCsrfToken : ""))
                .replace("{{RAW_CLIENT_ID}}", escapeHtml(tx.clientId != null ? tx.clientId : ""))
                .replace("{{CLIENT_NAME}}", escapeHtml(client.name))
                .replace("{{CLIENT_BRAND}}", escapeHtml(client.brand))
                .replace("{{CLIENT_BADGE}}", escapeHtml(client.badge))
                .replace("{{CLIENT_HOST}}", escapeHtml(client.host))
                .replace("{{CLIENT_ICON}}", client.iconSvg)
                .replace("{{REDIRECT_URI}}", escapeHtml(tx.redirectUri != null ? tx.redirectUri : ""))
                .replace("{{SCOPES_HTML}}", scopesHtml.toString())
                .replace("{{SCOPES_COUNT}}", String.valueOf(scopeCount))
                .replace("{{GOOGLE_CLIENT_ID}}", escapeHtml(googleClientId))
                .replace("{{IS_AUTHENTICATED}}", String.valueOf(isAuthenticated))
                .replace("{{USER_NAME}}", escapeHtml(userName))
                .replace("{{USER_EMAIL}}", escapeHtml(userEmail))
                .replace("{{USER_INITIAL}}", escapeHtml(userInitial))
                .replace("{{SESSION_TOKEN}}", escapeHtml(effectiveSessionToken))
                .replace("{{AUTH_SESSION_DISPLAY}}", isAuthenticated ? "flex" : "none")
                .replace("{{LOGIN_BOX_DISPLAY}}", isAuthenticated ? "none" : "block");

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .header("Cache-Control", "no-store")
                .header("Pragma", "no-cache")
                .header("Referrer-Policy", "same-origin")
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Frame-Options", "DENY")
                .header("Set-Cookie", buildCsrfCookieHeader(req, tx.rawCsrfToken != null ? tx.rawCsrfToken : "", 2 * 60 * 60))
                .body(rendered);
    }

    private String getAuthorizeHtmlTemplate() {
        return """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
              <title>Authorize PlacePrep MCP Connector - PlacePrep</title>
              <link rel="icon" type="image/svg+xml" href="/logo.svg">
              <link rel="preconnect" href="https://fonts.googleapis.com">
              <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
              <link href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@600;700&family=Inter:wght@400;500;600;700&family=JetBrains+Mono:wght@400;500;600&display=swap" rel="stylesheet">
              <script src="https://accounts.google.com/gsi/client" async defer></script>
              <style>
                :root {
                  --bg: #09090B;
                  --card: #121215;
                  --card-inner: #16161B;
                  --card-subtle: #1C1C22;
                  --border: rgba(255, 255, 255, 0.08);
                  --border-focus: rgba(255, 42, 84, 0.6);
                  --border-prominent: rgba(255, 255, 255, 0.16);
                  --text: #F4F2ED;
                  --text-muted: #A1A1AA;
                  --text-sub: #71717A;
                  --primary: #FF2A54;
                  --primary-hover: #E01E45;
                  --primary-gradient: linear-gradient(135deg, #FF2A54 0%, #D91B41 100%);
                  --accent: #FF2A54;
                  --accent-subtle: rgba(255, 42, 84, 0.12);
                  --read-color: #F4F2ED;
                  --read-bg: rgba(255, 255, 255, 0.05);
                  --read-border: rgba(255, 255, 255, 0.08);
                  --write-color: #FBBF24;
                  --write-bg: rgba(251, 191, 36, 0.12);
                  --write-border: rgba(251, 191, 36, 0.35);
                  --crimson-subtle: rgba(255, 42, 84, 0.12);
                  --crimson-border: rgba(255, 42, 84, 0.3);
                  --success: #34D399;
                }

                * { box-sizing: border-box; margin: 0; padding: 0; }

                body {
                  background-color: var(--bg);
                  background-image:
                    radial-gradient(circle at 50% 0%, rgba(255, 42, 84, 0.12), transparent 45%),
                    radial-gradient(circle at 80% 90%, rgba(255, 42, 84, 0.04), transparent 40%);
                  color: var(--text);
                  font-family: 'Inter', -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                  min-height: 100vh;
                  display: flex;
                  justify-content: center;
                  align-items: center;
                  padding: 28px 16px;
                  overflow-x: hidden;
                }

                .auth-wrapper {
                  max-width: 520px;
                  width: 100%;
                }

                .card {
                  background: var(--card);
                  border: 1px solid var(--border);
                  border-radius: 24px;
                  padding: 32px 28px;
                  box-shadow: 0 28px 80px -16px rgba(0, 0, 0, 0.85), 0 0 0 1px rgba(255, 42, 84, 0.12);
                  position: relative;
                }

                /* Header bar */
                .header-bar {
                  display: flex;
                  justify-content: space-between;
                  align-items: center;
                  padding-bottom: 20px;
                  border-bottom: 1px solid var(--border);
                  margin-bottom: 20px;
                }

                .brand-group {
                  display: flex;
                  align-items: center;
                  gap: 12px;
                }

                .brand-title {
                  font-family: 'Cormorant Garamond', Georgia, serif;
                  font-size: 1.6rem;
                  font-weight: 700;
                  letter-spacing: 0.12em;
                  color: #fff;
                  line-height: 1;
                }

                .brand-tagline {
                  font-size: 0.68rem;
                  letter-spacing: 0.22em;
                  text-transform: uppercase;
                  color: #94a3b8;
                  margin-top: 4px;
                }

                /* Language Switcher */
                .lang-switcher {
                  display: flex;
                  background: rgba(255, 255, 255, 0.04);
                  border: 1px solid var(--border);
                  border-radius: 9999px;
                  padding: 2px;
                  gap: 2px;
                }

                .lang-pill {
                  background: transparent;
                  border: none;
                  color: var(--text-muted);
                  font-size: 0.72rem;
                  font-weight: 600;
                  padding: 4px 8px;
                  border-radius: 9999px;
                  cursor: pointer;
                  transition: all 0.15s ease;
                }

                .lang-pill:hover {
                  color: var(--text);
                }

                .lang-pill.active {
                  background: var(--primary);
                  color: #fff;
                }

                /* MCP Protocol Master Badge */
                .mcp-protocol-ribbon {
                  display: flex;
                  align-items: center;
                  justify-content: space-between;
                  background: rgba(255, 42, 84, 0.06);
                  border: 1px solid rgba(255, 42, 84, 0.22);
                  border-radius: 12px;
                  padding: 10px 14px;
                  margin-bottom: 18px;
                }

                .mcp-ribbon-left {
                  display: flex;
                  align-items: center;
                  gap: 8px;
                }

                .mcp-pulse-dot {
                  width: 8px;
                  height: 8px;
                  border-radius: 50%;
                  background: #FF2A54;
                  box-shadow: 0 0 10px #FF2A54;
                  animation: pulseDot 2s ease infinite;
                }

                @keyframes pulseDot {
                  0%, 100% { opacity: 1; transform: scale(1); }
                  50% { opacity: 0.4; transform: scale(0.85); }
                }

                .mcp-ribbon-title {
                  font-size: 0.72rem;
                  font-weight: 700;
                  letter-spacing: 0.1em;
                  color: #F4F2ED;
                  text-transform: uppercase;
                }

                .mcp-ribbon-meta {
                  font-size: 0.68rem;
                  font-family: 'JetBrains Mono', ui-monospace, monospace;
                  color: #FDA4AF;
                  background: rgba(255, 42, 84, 0.12);
                  padding: 2px 7px;
                  border-radius: 4px;
                }

                /* Client Box */
                .client-box {
                  background: var(--card-inner);
                  border: 1px solid rgba(255, 255, 255, 0.08);
                  border-radius: 16px;
                  padding: 16px;
                  display: flex;
                  align-items: flex-start;
                  gap: 14px;
                  margin-bottom: 18px;
                }

                .client-icon-wrapper {
                  width: 48px;
                  height: 48px;
                  border-radius: 14px;
                  background: rgba(255, 255, 255, 0.05);
                  border: 1px solid var(--border);
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  color: #fda4af;
                  flex-shrink: 0;
                }

                .client-info-meta {
                  flex: 1;
                  min-width: 0;
                }

                .client-headline {
                  display: flex;
                  align-items: center;
                  gap: 8px;
                  flex-wrap: wrap;
                  margin-bottom: 4px;
                }

                .client-name {
                  font-size: 1.1rem;
                  font-weight: 700;
                  color: #fff;
                }

                .client-brand-badge {
                  font-size: 0.65rem;
                  font-weight: 700;
                  padding: 2px 8px;
                  border-radius: 4px;
                  background: rgba(255, 42, 84, 0.15);
                  color: #ff8da4;
                  border: 1px solid rgba(255, 42, 84, 0.3);
                  text-transform: uppercase;
                  letter-spacing: 0.06em;
                }

                .client-desc {
                  font-size: 0.82rem;
                  color: var(--text-muted);
                  line-height: 1.45;
                  margin-bottom: 8px;
                }

                .client-host-pill {
                  display: inline-flex;
                  align-items: center;
                  gap: 5px;
                  font-size: 0.72rem;
                  color: #A1A1AA;
                  font-family: 'JetBrains Mono', ui-monospace, monospace;
                  background: rgba(0, 0, 0, 0.35);
                  padding: 3px 8px;
                  border-radius: 6px;
                  border: 1px solid rgba(255, 255, 255, 0.05);
                }

                .client-id-raw {
                  display: none;
                }

                /* MCP Tool Schemas Accordion / Showcase */
                .mcp-schemas-section {
                  margin-bottom: 20px;
                  background: rgba(255, 255, 255, 0.02);
                  border: 1px solid rgba(255, 255, 255, 0.06);
                  border-radius: 14px;
                  overflow: hidden;
                }

                .mcp-schemas-header {
                  padding: 12px 14px;
                  display: flex;
                  justify-content: space-between;
                  align-items: center;
                  cursor: pointer;
                  user-select: none;
                  background: rgba(255, 255, 255, 0.03);
                  transition: background 0.15s ease;
                }

                .mcp-schemas-header:hover {
                  background: rgba(255, 255, 255, 0.06);
                }

                .mcp-schemas-title-left {
                  display: flex;
                  align-items: center;
                  gap: 8px;
                }

                .mcp-schemas-title {
                  font-size: 0.76rem;
                  font-weight: 700;
                  letter-spacing: 0.08em;
                  text-transform: uppercase;
                  color: #F4F2ED;
                }

                .mcp-badge-counter {
                  font-size: 0.65rem;
                  font-weight: 700;
                  background: rgba(255, 42, 84, 0.12);
                  color: #FF8DA4;
                  border: 1px solid rgba(255, 42, 84, 0.28);
                  padding: 2px 7px;
                  border-radius: 9999px;
                }

                .mcp-chevron {
                  transition: transform 0.2s cubic-bezier(0.16, 1, 0.3, 1);
                  color: #71717A;
                }

                .mcp-schemas-body {
                  padding: 12px 14px;
                  display: none;
                  border-top: 1px solid rgba(255, 255, 255, 0.06);
                }

                .mcp-tool-pill-list {
                  display: grid;
                  grid-template-columns: 1fr;
                  gap: 8px;
                  margin-bottom: 12px;
                }

                .mcp-tool-item {
                  background: #0E0F14;
                  border: 1px solid rgba(255, 255, 255, 0.06);
                  border-radius: 8px;
                  padding: 8px 10px;
                }

                .mcp-tool-name {
                  font-family: 'JetBrains Mono', ui-monospace, monospace;
                  font-size: 0.76rem;
                  font-weight: 600;
                  color: #F4F2ED;
                }

                .mcp-tool-desc {
                  font-size: 0.72rem;
                  color: #A1A1AA;
                  margin-top: 2px;
                }

                .mcp-schema-code-block {
                  background: #070709;
                  border: 1px solid rgba(255, 255, 255, 0.06);
                  border-radius: 8px;
                  padding: 10px;
                  font-family: 'JetBrains Mono', ui-monospace, monospace;
                  font-size: 0.68rem;
                  color: #E2E8F0;
                  line-height: 1.5;
                  overflow-x: auto;
                }

                /* Permissions section */
                .perms-section {
                  margin-bottom: 20px;
                }

                .perms-header {
                  display: flex;
                  justify-content: space-between;
                  align-items: center;
                  margin-bottom: 10px;
                }

                .perms-title {
                  font-size: 0.75rem;
                  font-weight: 700;
                  text-transform: uppercase;
                  letter-spacing: 0.08em;
                  color: var(--text-sub);
                }

                .perms-count {
                  font-size: 0.7rem;
                  font-weight: 600;
                  color: #94a3b8;
                  background: rgba(255, 255, 255, 0.06);
                  padding: 1px 7px;
                  border-radius: 9999px;
                }

                .scope-card {
                  background: rgba(255, 255, 255, 0.02);
                  border: 1px solid rgba(255, 255, 255, 0.05);
                  border-radius: 10px;
                  padding: 10px 12px;
                  margin-bottom: 8px;
                }

                .scope-row {
                  display: flex;
                  flex-direction: column;
                  gap: 3px;
                }

                .scope-title-group {
                  display: flex;
                  justify-content: space-between;
                  align-items: center;
                }

                .scope-left {
                  display: flex;
                  align-items: center;
                  gap: 8px;
                }

                .scope-type-icon {
                  flex-shrink: 0;
                  color: #94a3b8;
                }

                .scope-card[data-scope*="write"] .scope-type-icon,
                .scope-card[data-scope*="all"] .scope-type-icon {
                  color: #fbbf24;
                }

                .scope-name {
                  font-size: 0.86rem;
                  font-weight: 600;
                  color: #f1f5f9;
                }

                .scope-badge {
                  font-size: 0.65rem;
                  font-weight: 700;
                  padding: 2px 8px;
                  border-radius: 9999px;
                  letter-spacing: 0.05em;
                  display: inline-flex;
                  align-items: center;
                }

                .badge-read {
                  background: var(--read-bg);
                  color: var(--read-color);
                  border: 1px solid var(--read-border);
                }

                .badge-write {
                  background: var(--write-bg);
                  color: var(--write-color);
                  border: 1px solid var(--write-border);
                }

                .scope-desc {
                  font-size: 0.76rem;
                  color: var(--text-muted);
                  line-height: 1.35;
                }

                .scope-code {
                  font-size: 0.68rem;
                  color: #64748b;
                  font-family: 'JetBrains Mono', ui-monospace, monospace;
                  margin-top: 2px;
                }

                /* Active User Session Card */
                .user-session-card {
                  display: flex;
                  align-items: center;
                  justify-content: space-between;
                  background: #0E0F14;
                  border: 1px solid rgba(255, 42, 84, 0.25);
                  border-radius: 14px;
                  padding: 14px 16px;
                  margin-bottom: 16px;
                }

                .user-session-left {
                  display: flex;
                  align-items: center;
                  gap: 12px;
                }

                .user-avatar-circle {
                  width: 42px;
                  height: 42px;
                  border-radius: 50%;
                  background: linear-gradient(135deg, #FF2A54 0%, #D91B41 100%);
                  color: #FFFFFF;
                  font-weight: 700;
                  font-size: 1.1rem;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  box-shadow: 0 4px 12px rgba(255, 42, 84, 0.35);
                  flex-shrink: 0;
                }

                .user-session-details {
                  display: flex;
                  flex-direction: column;
                  gap: 2px;
                }

                .user-session-name {
                  font-size: 0.92rem;
                  font-weight: 700;
                  color: #F4F2ED;
                }

                .user-session-email {
                  font-size: 0.76rem;
                  color: #A1A1AA;
                  font-family: 'JetBrains Mono', monospace;
                }

                .user-session-badge {
                  display: inline-flex;
                  align-items: center;
                  gap: 4px;
                  font-size: 0.65rem;
                  color: #34D399;
                  font-weight: 600;
                  margin-top: 2px;
                }

                .btn-switch-account {
                  background: rgba(255, 255, 255, 0.05);
                  border: 1px solid rgba(255, 255, 255, 0.12);
                  color: #A1A1AA;
                  font-size: 0.72rem;
                  font-weight: 600;
                  padding: 6px 12px;
                  border-radius: 8px;
                  cursor: pointer;
                  transition: all 0.15s ease;
                }

                .btn-switch-account:hover {
                  background: rgba(255, 255, 255, 0.1);
                  color: #F4F2ED;
                  border-color: rgba(255, 255, 255, 0.2);
                }

                /* Application Login Section in Editorial Bento */
                .auth-box-section {
                  background: var(--card-inner);
                  border: 1px solid rgba(255, 255, 255, 0.06);
                  border-radius: 16px;
                  padding: 18px;
                  margin-bottom: 20px;
                }

                .auth-box-header {
                  display: flex;
                  align-items: center;
                  justify-content: space-between;
                  margin-bottom: 14px;
                }

                .auth-box-title {
                  font-size: 0.76rem;
                  font-weight: 700;
                  letter-spacing: 0.08em;
                  text-transform: uppercase;
                  color: #F4F2ED;
                }

                .auth-tabs-tray {
                  display: flex;
                  background: rgba(0, 0, 0, 0.4);
                  border: 1px solid var(--border);
                  border-radius: 9999px;
                  padding: 2px;
                  gap: 2px;
                }

                .auth-tab-btn {
                  background: transparent;
                  border: none;
                  color: var(--text-muted);
                  font-size: 0.7rem;
                  font-weight: 600;
                  padding: 4px 10px;
                  border-radius: 9999px;
                  cursor: pointer;
                  transition: all 0.15s ease;
                }

                .auth-tab-btn.active {
                  background: rgba(255, 255, 255, 0.1);
                  color: #fff;
                }

                /* Google Sign In */
                .google-container {
                  margin: 12px 0;
                  display: flex;
                  flex-direction: column;
                  align-items: center;
                  gap: 8px;
                }

                .google-btn-wrapper {
                  display: flex;
                  justify-content: center;
                  width: 100%;
                  overflow: hidden;
                }

                .status-msg {
                  display: none;
                  font-size: 0.8rem;
                  color: #e26d75;
                  text-align: center;
                }

                /* Divider */
                .divider {
                  display: flex;
                  align-items: center;
                  text-align: center;
                  margin: 14px 0;
                  color: var(--text-sub);
                  font-size: 0.72rem;
                  text-transform: uppercase;
                  letter-spacing: 0.08em;
                }

                .divider span:first-child, .divider span:last-child {
                  flex: 1;
                  border-bottom: 1px solid var(--border);
                }

                .divider span:nth-child(2) {
                  padding: 0 10px;
                }

                /* Credentials Form */
                .form-group {
                  margin-bottom: 12px;
                }

                label {
                  display: block;
                  margin-bottom: 5px;
                  font-size: 0.76rem;
                  font-weight: 600;
                  color: var(--text-muted);
                  letter-spacing: 0.02em;
                }

                .input-wrapper {
                  position: relative;
                }

                input {
                  width: 100%;
                  padding: 10px 14px;
                  border-radius: 10px;
                  background: #090A10;
                  border: 1px solid rgba(255, 255, 255, 0.09);
                  color: var(--text);
                  font-size: 0.92rem;
                  font-family: inherit;
                  transition: border-color 0.15s ease, box-shadow 0.15s ease;
                }

                input:focus {
                  outline: none;
                  border-color: var(--primary);
                  box-shadow: 0 0 0 3px rgba(255, 42, 84, 0.2);
                }

                .password-input {
                  padding-right: 42px;
                }

                .toggle-password-btn {
                  position: absolute;
                  right: 8px;
                  top: 50%;
                  transform: translateY(-50%);
                  background: transparent;
                  border: none;
                  color: #71717A;
                  padding: 6px;
                  cursor: pointer;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  border-radius: 6px;
                  transition: color 0.15s ease;
                }

                .toggle-password-btn:hover {
                  color: var(--text);
                }

                /* Buttons row */
                .actions-row {
                  display: flex;
                  gap: 10px;
                  margin-top: 18px;
                }

                .btn {
                  flex: 1;
                  padding: 12px 20px;
                  border-radius: 9999px;
                  font-size: 0.92rem;
                  font-weight: 600;
                  cursor: pointer;
                  border: none;
                  transition: all 0.15s cubic-bezier(0.16, 1, 0.3, 1);
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  gap: 8px;
                  text-decoration: none;
                  min-height: 48px;
                }

                .btn-primary {
                  background: var(--primary-gradient);
                  color: #fff;
                  box-shadow: 0 4px 18px rgba(255, 42, 84, 0.4), inset 0 1px 0 rgba(255, 255, 255, 0.25);
                  border: 1px solid rgba(255, 255, 255, 0.2);
                }

                .btn-primary:hover:not(:disabled) {
                  opacity: 0.96;
                  box-shadow: 0 6px 24px rgba(255, 42, 84, 0.5), inset 0 1px 0 rgba(255, 255, 255, 0.3);
                }

                .btn-primary:active:not(:disabled) {
                  transform: scale(0.97);
                }

                .btn-primary:disabled {
                  opacity: 0.65;
                  cursor: not-allowed;
                }

                .btn-secondary {
                  background: rgba(255, 255, 255, 0.04);
                  color: var(--text-muted);
                  border: 1px solid rgba(255, 255, 255, 0.12);
                  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.05);
                }

                .btn-secondary:hover {
                  background: rgba(255, 255, 255, 0.08);
                  color: var(--text);
                  border-color: rgba(255, 255, 255, 0.2);
                }

                .btn-secondary:active {
                  transform: scale(0.98);
                }

                /* Spinner */
                .spinner {
                  width: 16px;
                  height: 16px;
                  border: 2px solid rgba(255, 255, 255, 0.3);
                  border-top-color: #fff;
                  border-radius: 50%;
                  animation: spin 0.8s linear infinite;
                }

                @keyframes spin {
                  to { transform: rotate(360deg); }
                }

                /* Trust Footer */
                .trust-footer {
                  margin-top: 18px;
                  padding-top: 14px;
                  border-top: 1px solid var(--border);
                  text-align: center;
                  font-size: 0.72rem;
                  color: var(--text-sub);
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  gap: 6px;
                }

                @media (max-width: 480px) {
                  body { padding: 12px 10px; }
                  .auth-wrapper { max-width: 100%; }
                  .card { padding: 20px 16px; border-radius: 18px; }
                  .header-bar { margin-bottom: 16px; padding-bottom: 14px; }
                  .brand-title { font-size: 1.35rem; }
                  .client-box { padding: 12px; margin-bottom: 14px; gap: 10px; }
                  .client-icon-wrapper { width: 40px; height: 40px; }
                  .perms-section { margin-bottom: 16px; }
                  .scope-card { padding: 8px 10px; margin-bottom: 6px; }
                  .actions-row { flex-direction: column-reverse; gap: 8px; margin-top: 14px; }
                  .btn-primary, .btn-secondary { height: 44px; font-size: 0.88rem; }
                }
              </style>
            </head>
            <body>
              <div class="auth-wrapper">
                <main class="card" role="main">
                  <!-- Header with PlacePrep branding & Language Switcher -->
                  <div class="header-bar">
                    <div class="brand-group">
                      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" width="40" height="40" aria-hidden="true" style="flex-shrink:0;">
                        <defs>
                          <linearGradient id="sigil-grad" x1="0%" y1="0%" x2="100%" y2="100%">
                            <stop offset="0%" stop-color="#FF2A54"/>
                            <stop offset="100%" stop-color="#FBBF24"/>
                          </linearGradient>
                        </defs>
                        <rect x="4" y="4" width="56" height="56" rx="16" fill="#121215" stroke="#FF2A54" stroke-width="1.5" stroke-opacity="0.3"/>
                        <path d="M20 46V18h16.5c7 0 11.5 3.8 11.5 10.1 0 6.5-4.7 10.5-12 10.5H28.5V46H20Z" fill="url(#sigil-grad)"/>
                        <path d="M28.5 32.1h7.1c3.2 0 4.9-1.5 4.9-4 0-2.6-1.7-4-4.9-4h-7.1v8Z" fill="#121215" opacity="0.9"/>
                      </svg>
                      <div>
                        <div class="brand-title">PLACEPREP</div>
                        <div class="brand-tagline" data-i18n="tagline">Focus. Discipline. Growth.</div>
                      </div>
                    </div>

                    <!-- Client-side instant language switcher -->
                    <div class="lang-switcher" role="radiogroup" aria-label="Language selection">
                      <button type="button" class="lang-pill active" data-lang="en" onclick="setLanguage('en')">EN</button>
                      <button type="button" class="lang-pill" data-lang="ta" onclick="setLanguage('ta')">தமிழ்</button>
                      <button type="button" class="lang-pill" data-lang="hi" onclick="setLanguage('hi')">हिन्दी</button>
                    </div>
                  </div>

                  <!-- MCP Protocol Banner -->
                  <div class="mcp-protocol-ribbon">
                    <div class="mcp-ribbon-left">
                      <span class="mcp-pulse-dot" aria-hidden="true"></span>
                      <span class="mcp-ribbon-title">MCP Protocol Connector &bull; v1.0</span>
                    </div>
                    <span class="mcp-ribbon-meta">RFC-7636 S256</span>
                  </div>

                  <!-- Client Request Info Box -->
                  <div class="client-box">
                    <div class="client-icon-wrapper">
                      {{CLIENT_ICON}}
                    </div>
                    <div class="client-info-meta">
                      <div class="client-headline">
                        <span class="client-name">{{CLIENT_NAME}}</span>
                        <span class="client-brand-badge">{{CLIENT_BADGE}}</span>
                      </div>
                      <div class="client-desc">
                        <span data-i18n="client_requests_access">is requesting authorization to connect with your PlacePrep account via Model Context Protocol.</span>
                      </div>
                      <div class="client-host-pill" title="Target callback origin">
                        <span data-i18n="callback_label">Callback:</span>
                        <span>{{CLIENT_HOST}}</span>
                      </div>
                      <span class="client-id-raw">{{RAW_CLIENT_ID}}</span>
                    </div>
                  </div>

                  <!-- MCP Registered Tool Schemas Showcase (Expandable) -->
                  <div class="mcp-schemas-section">
                    <div class="mcp-schemas-header" id="mcp-header-btn" onclick="toggleMcpSchemas()">
                      <div class="mcp-schemas-title-left">
                        <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#FF2A54" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>
                        <span class="mcp-schemas-title">Registered MCP Tool Schemas</span>
                      </div>
                      <div style="display:flex; align-items:center; gap:8px;">
                        <span class="mcp-badge-counter">6 Tools</span>
                        <svg id="mcp-chevron-icon" class="mcp-chevron" xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="6 9 12 15 18 9"/></svg>
                      </div>
                    </div>
                    <div class="mcp-schemas-body" id="mcp-schemas-content">
                      <div class="mcp-tool-pill-list">
                        <div class="mcp-tool-item">
                          <div class="mcp-tool-name">placeprep_get_daily_tasks(filter, limit)</div>
                          <div class="mcp-tool-desc">Retrieves prioritized prep missions, deadlines, and progress states.</div>
                        </div>
                        <div class="mcp-tool-item">
                          <div class="mcp-tool-name">placeprep_create_task(title, category, durationMinutes)</div>
                          <div class="mcp-tool-desc">Schedules focused coding or interview milestones with difficulty ratings.</div>
                        </div>
                        <div class="mcp-tool-item">
                          <div class="mcp-tool-name">placeprep_get_progress_matrix(includeBreakdown)</div>
                          <div class="mcp-tool-desc">Returns multi-axis readiness vectors, streak history, and weak spots.</div>
                        </div>
                        <div class="mcp-tool-item">
                          <div class="mcp-tool-name">placeprep_run_code_sandbox(language, code)</div>
                          <div class="mcp-tool-desc">Compiles and evaluates candidate code against isolated runtime test cases.</div>
                        </div>
                      </div>
                      <pre class="mcp-schema-code-block"><code>// Schema excerpt: placeprep_get_daily_tasks
{
  "type": "function",
  "name": "placeprep_get_daily_tasks",
  "parameters": {
    "type": "object",
    "properties": {
      "status": { "type": "string", "enum": ["PENDING", "COMPLETED", "ALL"] },
      "limit": { "type": "integer", "default": 10 }
    },
    "required": ["status"]
  }
}</code></pre>
                    </div>
                  </div>

                  <!-- Requested Permissions & Scopes -->
                  <div class="perms-section">
                    <div class="perms-header">
                      <span class="perms-title" data-i18n="perms_header">Requested Permissions</span>
                      <span class="perms-count">{{SCOPES_COUNT}}</span>
                    </div>
                    <div class="scopes-list">
                      {{SCOPES_HTML}}
                    </div>
                  </div>

                  <!-- Application Login Panel in Editorial Bento -->
                  <div class="auth-box-section">
                    <!-- 1-Click Authenticated Session State (Active User) -->
                    <div id="auth-session-card" style="display: {{AUTH_SESSION_DISPLAY}};" class="user-session-card">
                      <div class="user-session-left">
                        <div class="user-avatar-circle">{{USER_INITIAL}}</div>
                        <div class="user-session-details">
                          <div class="user-session-name">{{USER_NAME}}</div>
                          <div class="user-session-email">{{USER_EMAIL}}</div>
                          <div class="user-session-badge">
                            <svg width="10" height="10" viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="12" r="10"/></svg>
                            Active PlacePrep Account
                          </div>
                        </div>
                      </div>
                      <button type="button" class="btn-switch-account" onclick="switchAccount()">Switch</button>
                    </div>

                    <!-- Hidden form for Google OAuth submit -->
                    <form id="google-consent-form" method="post" action="/oauth/consent" style="display:none;">
                      <input type="hidden" name="transaction_id" value="{{TX_ID}}">
                      <input type="hidden" name="csrf_token" value="{{CSRF_TOKEN}}">
                      <input type="hidden" name="decision" value="approve">
                      <input type="hidden" id="google-credential-input" name="google_credential" value="">
                    </form>

                    <!-- Main Consent & Auth Form -->
                    <form method="post" action="/oauth/consent" id="auth-form">
                      <input type="hidden" name="transaction_id" value="{{TX_ID}}">
                      <input type="hidden" name="csrf_token" value="{{CSRF_TOKEN}}">
                      <input type="hidden" id="session-token-input" name="session_token" value="{{SESSION_TOKEN}}">

                      <!-- Unauthenticated Login Box (Password / Google) -->
                      <div id="login-box" style="display: {{LOGIN_BOX_DISPLAY}};">
                        <div class="auth-box-header">
                          <span class="auth-box-title" data-i18n="auth_section_title">Authorize &amp; Sign In</span>
                          <div class="auth-tabs-tray">
                            <button type="button" class="auth-tab-btn active" id="tab-password" onclick="switchAuthTab('password')">Password</button>
                            <button type="button" class="auth-tab-btn" id="tab-google" onclick="switchAuthTab('google')">Google</button>
                          </div>
                        </div>

                        <!-- Google OAuth Container -->
                        <div id="pane-google" style="display:none;" class="google-container">
                          <div id="g_id_onload"
                               data-client_id="{{GOOGLE_CLIENT_ID}}"
                               data-context="signin"
                               data-callback="handleGoogleCredential"
                               data-auto_prompt="false">
                          </div>
                          <div class="google-btn-wrapper">
                            <div class="g_id_signin"
                                 data-type="standard"
                                 data-shape="rectangular"
                                 data-theme="filled_black"
                                 data-text="signin_with"
                                 data-size="large"
                                 data-logo_alignment="left"
                                 data-width="416">
                            </div>
                          </div>
                          <div id="google-status" class="status-msg" role="status" aria-live="polite"></div>
                        </div>

                        <!-- Email & Password Form Inputs -->
                        <div id="pane-password">
                          <div class="form-group">
                            <label for="identifier" data-i18n="label_identifier">Email or Username</label>
                            <input id="identifier" name="identifier" autocomplete="username" placeholder="student@example.com">
                          </div>

                          <div class="form-group">
                            <label for="password" data-i18n="label_password">Password</label>
                            <div class="input-wrapper">
                              <input id="password" name="password" type="password" class="password-input" autocomplete="current-password" placeholder="••••••••">
                              <button type="button" id="toggle-password" class="toggle-password-btn" aria-label="Toggle password visibility" title="Toggle password visibility">
                                <svg id="eye-show" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>
                                <svg id="eye-hide" style="display:none;" xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
                              </button>
                            </div>
                          </div>
                        </div>
                      </div>

                      <div class="actions-row">
                        <button type="submit" name="decision" value="approve" id="btn-approve" class="btn btn-primary">
                          <span data-i18n="btn_authorize">Authorize MCP Connector</span>
                          <svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>
                        </button>
                        <button type="submit" name="decision" value="reject" id="btn-cancel" class="btn btn-secondary">
                          <span data-i18n="btn_cancel">Decline</span>
                        </button>
                      </div>
                    </form>
                  </div>

                  <!-- Trust & Security Footer -->
                  <div class="trust-footer">
                    <svg xmlns="http://www.w3.org/2000/svg" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                    <span data-i18n="trust_note">Secured via OAuth 2.1 • PKCE S256 • Scoped MCP Bearer Token</span>
                  </div>
                </main>
              </div>

              <script>
                const i18n = {
                  en: {
                    tagline: "Focus. Discipline. Growth.",
                    client_requests_access: "is requesting authorization to connect with your PlacePrep account via Model Context Protocol.",
                    callback_label: "Callback:",
                    perms_header: "Requested Permissions",
                    auth_section_title: "Authorize & Sign In",
                    read_badge: "READ",
                    write_badge: "WRITE",
                    scope_tasks_read_title: "Tasks",
                    scope_tasks_read_desc: "View your tasks, milestones, and daily schedule",
                    scope_tasks_write_title: "Task Management",
                    scope_tasks_write_desc: "Create, update, reschedule, and complete tasks",
                    scope_progress_read_title: "Preparation Progress",
                    scope_progress_read_desc: "View readiness diagnostics, analytics, and consistency scores",
                    scope_profile_read_title: "Account Profile",
                    scope_profile_read_desc: "View your profile information, target company tracks, and settings",
                    label_identifier: "Email or Username",
                    placeholder_identifier: "student@example.com",
                    label_password: "Password",
                    btn_authorize: "Authorize MCP Connector",
                    btn_authorizing: "Connecting to MCP...",
                    btn_cancel: "Decline",
                    google_verifying: "Verifying Google authentication...",
                    trust_note: "Secured via OAuth 2.1 • PKCE S256 • Scoped MCP Bearer Token"
                  },
                  ta: {
                    tagline: "கவனம். ஒழுக்கம். வளர்ச்சி.",
                    client_requests_access: "Model Context Protocol வழியே உங்கள் PlacePrep கணக்கை அணுக அனுமதி கோருகிறது.",
                    callback_label: "திரும்பும் முகவரி:",
                    perms_header: "கோரப்பட்ட அனுமதிகள்",
                    auth_section_title: "அங்கீகரித்து உள்நுழையவும்",
                    read_badge: "பார்வை",
                    write_badge: "மாற்று",
                    scope_tasks_read_title: "பணிகள்",
                    scope_tasks_read_desc: "உங்கள் பணிகள், மைல்கற்கள் மற்றும் தினசரி அட்டவணையைப் பார்க்கவும்",
                    scope_tasks_write_title: "பணி மேலாண்மை",
                    scope_tasks_write_desc: "உங்கள் பணிகளை உருவாக்கவும், புதுப்பிக்கவும், நிர்வகிக்கவும்",
                    scope_progress_read_title: "தயாரிப்பு முன்னேற்றம்",
                    scope_progress_read_desc: "உங்கள் பகுப்பாய்வு, தொடர்ச்சி மற்றும் தயார்நிலை அளவீடுகளைப் பார்க்கவும்",
                    scope_profile_read_title: "சுயவிவரம்",
                    scope_profile_read_desc: "உங்கள் சுயவிவர தகவல் மற்றும் இலக்கு பணிகளைப் பார்க்கவும்",
                    label_identifier: "மின்னஞ்சல் அல்லது பயனர்பெயர்",
                    placeholder_identifier: "student@example.com",
                    label_password: "கடவுச்சொல்",
                    btn_authorize: "MCP இணைப்பியை அங்கீகரி",
                    btn_authorizing: "இணைக்கிறது...",
                    btn_cancel: "நிராகரி",
                    google_verifying: "Google உள்நுழைவு சரிபார்க்கப்படுகிறது...",
                    trust_note: "OAuth 2.1 • PKCE S256 • மறைகுறியாக்கப்பட்ட MCP டோக்கன் மூலம் பாதுகாப்பானது"
                  },
                  hi: {
                    tagline: "फोकस. अनुशासन. विकास.",
                    client_requests_access: "Model Context Protocol के माध्यम से आपके PlacePrep खाते तक पहुँचने की अनुमति का अनुरोध कर रहा है.",
                    callback_label: "कॉलबैक:",
                    perms_header: "अनुरोधित अनुमतियाँ",
                    auth_section_title: "अधिकृत करें और साइन इन करें",
                    read_badge: "पठन",
                    write_badge: "लेखन",
                    scope_tasks_read_title: "कार्य",
                    scope_tasks_read_desc: "अपने कार्य, मील के पत्थर और दैनिक कार्यक्रम देखें",
                    scope_tasks_write_title: "कार्य प्रबंधन",
                    scope_tasks_write_desc: "अपने कार्य बनाएं, अपडेट करें और प्रबंधित करें",
                    scope_progress_read_title: "तैयारी प्रगति",
                    scope_progress_read_desc: "अपने एनालिटिक्स, स्ट्रीक और तैयारी मेट्रिक्स देखें",
                    scope_profile_read_title: "खाता प्रोफ़ाइल",
                    scope_profile_read_desc: "अपनी प्रोफ़ाइल जानकारी और लक्ष्य ट्रैक देखें",
                    label_identifier: "ईमेल या यूज़रनेम",
                    placeholder_identifier: "student@example.com",
                    label_password: "पासवर्ड",
                    btn_authorize: "MCP कनेक्टर अधिकृत करें",
                    btn_authorizing: "कनेक्ट हो रहा है...",
                    btn_cancel: "अस्वीकार करें",
                    google_verifying: "Google साइन-इन सत्यापित किया जा रहा है...",
                    trust_note: "OAuth 2.1 • PKCE S256 • एन्क्रिप्टेड MCP टोकन द्वारा सुरक्षित"
                  }
                };

                let currentLang = 'en';

                function setLanguage(lang) {
                  if (!i18n[lang]) lang = 'en';
                  currentLang = lang;
                  try { localStorage.setItem('placeprep.ui-language', lang); } catch (e) {}

                  document.querySelectorAll('.lang-pill').forEach(btn => {
                    btn.classList.toggle('active', btn.getAttribute('data-lang') === lang);
                  });

                  const dict = i18n[lang];
                  document.querySelectorAll('[data-i18n]').forEach(el => {
                    const key = el.getAttribute('data-i18n');
                    if (dict[key]) {
                      el.textContent = dict[key];
                    }
                  });

                  const ident = document.getElementById('identifier');
                  if (ident && dict.placeholder_identifier) {
                    ident.placeholder = dict.placeholder_identifier;
                  }
                }

                // Toggle MCP tool schemas view
                function toggleMcpSchemas() {
                  const content = document.getElementById('mcp-schemas-content');
                  const chevron = document.getElementById('mcp-chevron-icon');
                  if (!content) return;
                  const isVisible = content.style.display === 'block';
                  content.style.display = isVisible ? 'none' : 'block';
                  if (chevron) {
                    chevron.style.transform = isVisible ? 'rotate(0deg)' : 'rotate(180deg)';
                  }
                }

                // Switch between password and Google login
                function switchAuthTab(tab) {
                  const panePwd = document.getElementById('pane-password');
                  const paneGgl = document.getElementById('pane-google');
                  const tabPwd = document.getElementById('tab-password');
                  const tabGgl = document.getElementById('tab-google');
                  const ident = document.getElementById('identifier');
                  const pwd = document.getElementById('password');

                  if (tab === 'google') {
                    if (panePwd) panePwd.style.display = 'none';
                    if (paneGgl) paneGgl.style.display = 'flex';
                    if (tabPwd) tabPwd.classList.remove('active');
                    if (tabGgl) tabGgl.classList.add('active');
                    if (ident) ident.required = false;
                    if (pwd) pwd.required = false;
                  } else {
                    if (panePwd) panePwd.style.display = 'block';
                    if (paneGgl) paneGgl.style.display = 'none';
                    if (tabPwd) tabPwd.classList.add('active');
                    if (tabGgl) tabGgl.classList.remove('active');
                    if (ident) ident.required = true;
                    if (pwd) pwd.required = true;
                  }
                }

                // Switch account handler
                function switchAccount() {
                  const sessionCard = document.getElementById('auth-session-card');
                  const loginBox = document.getElementById('login-box');
                  const sessionInput = document.getElementById('session-token-input');
                  if (sessionCard) sessionCard.style.display = 'none';
                  if (loginBox) loginBox.style.display = 'block';
                  if (sessionInput) sessionInput.value = '';
                  const ident = document.getElementById('identifier');
                  const pwd = document.getElementById('password');
                  if (ident) ident.required = true;
                  if (pwd) pwd.required = true;
                }

                // Check local storage for PlacePrep web session if unauthenticated
                (function() {
                  const isAuth = "{{IS_AUTHENTICATED}}" === "true";
                  if (!isAuth) {
                    try {
                      const localToken = localStorage.getItem('placeprep.token');
                      const urlParams = new URLSearchParams(window.location.search);
                      if (localToken && !urlParams.has('session_token')) {
                        urlParams.set('session_token', localToken);
                        window.location.search = urlParams.toString();
                        return;
                      }
                    } catch (e) {}
                    const ident = document.getElementById('identifier');
                    const pwd = document.getElementById('password');
                    if (ident) ident.required = true;
                    if (pwd) pwd.required = true;
                  }
                })();

                // Initialize language preference
                (function() {
                  let saved = 'en';
                  try {
                    saved = localStorage.getItem('placeprep.ui-language') || 'en';
                  } catch (e) {}
                  if (saved === 'tamil') saved = 'ta';
                  if (saved === 'hindi') saved = 'hi';
                  if (saved === 'english') saved = 'en';
                  if (saved !== 'en' && saved !== 'ta' && saved !== 'hi') saved = 'en';
                  setLanguage(saved);
                })();

                // Password toggle
                const toggleBtn = document.getElementById('toggle-password');
                const pwdInput = document.getElementById('password');
                const eyeShow = document.getElementById('eye-show');
                const eyeHide = document.getElementById('eye-hide');

                if (toggleBtn && pwdInput) {
                  toggleBtn.addEventListener('click', function() {
                    const isPwd = pwdInput.type === 'password';
                    pwdInput.type = isPwd ? 'text' : 'password';
                    eyeShow.style.display = isPwd ? 'none' : 'block';
                    eyeHide.style.display = isPwd ? 'block' : 'none';
                  });
                }

                // Form submit handler with double-submit guard
                const authForm = document.getElementById('auth-form');
                const approveBtn = document.getElementById('btn-approve');
                const cancelBtn = document.getElementById('btn-cancel');

                if (authForm && approveBtn) {
                  authForm.addEventListener('submit', function(e) {
                    if (document.activeElement === cancelBtn) return;

                    const sessionInput = document.getElementById('session-token-input');
                    const hasSession = sessionInput && sessionInput.value && sessionInput.value.trim() !== '';
                    const sessionCard = document.getElementById('auth-session-card');
                    const isSessionVisible = sessionCard && sessionCard.style.display !== 'none';

                    if (!hasSession && !isSessionVisible) {
                      if (!authForm.checkValidity()) return;
                    }

                    approveBtn.disabled = true;
                    const dict = i18n[currentLang] || i18n.en;
                    approveBtn.innerHTML = '<span class="spinner" aria-hidden="true"></span> <span>' + dict.btn_authorizing + '</span>';
                  });
                }

                // Google callback handler
                function handleGoogleCredential(response) {
                  if (response && response.credential) {
                    const statusEl = document.getElementById('google-status');
                    const dict = i18n[currentLang] || i18n.en;
                    if (statusEl) {
                      statusEl.textContent = dict.google_verifying;
                      statusEl.style.display = 'block';
                    }
                    document.getElementById('google-credential-input').value = response.credential;
                    document.getElementById('google-consent-form').submit();
                  }
                }
              </script>
            </body>
            </html>
            """;
    }

    private String renderErrorHtml(String title, String message) {
        String template = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
              <title>{{TITLE}} - PlacePrep</title>
              <link rel="icon" type="image/svg+xml" href="/logo.svg">
              <link rel="preconnect" href="https://fonts.googleapis.com">
              <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
              <link href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@600;700&family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
              <style>
                :root {
                  --bg: #07080d;
                  --card: #0f121b;
                  --border: rgba(255, 255, 255, 0.08);
                  --text: #f3f4f6;
                  --text-muted: #9ca3af;
                  --primary: #e11d48;
                  --primary-gradient: linear-gradient(135deg, #e11d48 0%, #be123c 60%, #9f1239 100%);
                }

                * { box-sizing: border-box; margin: 0; padding: 0; }

                body {
                  background-color: var(--bg);
                  background-image:
                    radial-gradient(circle at 50% 0%, rgba(225, 29, 72, 0.12), transparent 45%);
                  color: var(--text);
                  font-family: 'Inter', -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                  min-height: 100vh;
                  display: flex;
                  justify-content: center;
                  align-items: center;
                  padding: 24px 16px;
                }

                .card {
                  background: var(--card);
                  border: 1px solid var(--border);
                  border-radius: 20px;
                  padding: 36px 32px;
                  max-width: 460px;
                  width: 100%;
                  text-align: center;
                  box-shadow: 0 24px 64px -12px rgba(0, 0, 0, 0.8), 0 0 0 1px rgba(225, 29, 72, 0.1);
                }

                .brand-header {
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  gap: 10px;
                  margin-bottom: 24px;
                }

                .brand-title {
                  font-family: 'Cormorant Garamond', Georgia, serif;
                  font-size: 1.45rem;
                  font-weight: 700;
                  letter-spacing: 0.12em;
                  color: #fff;
                }

                .error-icon-box {
                  width: 56px;
                  height: 56px;
                  border-radius: 16px;
                  background: rgba(225, 29, 72, 0.12);
                  border: 1px solid rgba(225, 29, 72, 0.3);
                  color: #fb7185;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  margin: 0 auto 18px auto;
                }

                h1 {
                  font-size: 1.25rem;
                  font-weight: 700;
                  color: #fff;
                  margin-bottom: 10px;
                }

                p {
                  color: var(--text-muted);
                  font-size: 0.92rem;
                  line-height: 1.5;
                  margin-bottom: 24px;
                }

                button {
                  width: 100%;
                  padding: 12px 20px;
                  border-radius: 10px;
                  border: none;
                  font-weight: 600;
                  font-size: 0.95rem;
                  cursor: pointer;
                  background: var(--primary-gradient);
                  color: #fff;
                  box-shadow: 0 4px 14px rgba(225, 29, 72, 0.35);
                  transition: all 0.15s ease;
                }

                button:hover {
                  opacity: 0.94;
                  transform: translateY(-1px);
                }

                .footer-note {
                  margin-top: 20px;
                  font-size: 0.74rem;
                  color: #64748b;
                  border-top: 1px solid var(--border);
                  padding-top: 14px;
                }
              </style>
            </head>
            <body>
              <div class="card" role="alert">
                <div class="brand-header">
                  <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" width="34" height="34" aria-hidden="true">
                    <rect x="4" y="4" width="56" height="56" rx="16" fill="#12141e" stroke="#4c1d24" stroke-width="2"/>
                    <path d="M20 46V18h16.5c7 0 11.5 3.8 11.5 10.1 0 6.5-4.7 10.5-12 10.5H28.5V46H20Z" fill="#e11d48"/>
                    <path d="M28.5 32.1h7.1c3.2 0 4.9-1.5 4.9-4 0-2.6-1.7-4-4.9-4h-7.1v8Z" fill="#12141e" opacity="0.85"/>
                  </svg>
                  <div class="brand-title">PLACEPREP</div>
                </div>

                <div class="error-icon-box">
                  <svg xmlns="http://www.w3.org/2000/svg" width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                </div>

                <h1>{{TITLE}}</h1>
                <p>{{MESSAGE}}</p>
                <button onclick="window.history.back()">Go Back &amp; Retry</button>
                <div class="footer-note">PlacePrep Authentication Gateway</div>
              </div>
            </body>
            </html>
            """;
        return template.replace("{{TITLE}}", escapeHtml(title != null ? title : "Authentication Error"))
                       .replace("{{MESSAGE}}", escapeHtml(message != null ? message : "An error occurred during authentication."));
    }

    @PostMapping(value = "/oauth/consent")
    public Object consent(
            HttpServletRequest request,
            @RequestParam("transaction_id") UUID transactionId,
            @RequestParam(value = "csrf_token", required = false) String csrfToken,
            @RequestParam("decision") String decision,
            @RequestParam(value = "identifier", required = false) String identifier,
            @RequestParam(value = "password", required = false) String password,
            @RequestParam(value = "google_credential", required = false) String googleCredential,
            @RequestParam(value = "session_token", required = false) String sessionToken
    ) {
        OAuthRepository.Transaction tx;
        try {
            tx = oAuthService.getTransaction(transactionId);
        } catch (Exception e) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML)
                    .body(renderErrorHtml("Authorization Session Expired", "This authorization transaction has expired or is invalid. Please restart the authorization in your AI tool or client."));
        }

        if (!"pending_authentication".equals(tx.status) && !"pending_consent".equals(tx.status)) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML)
                    .body(renderErrorHtml("Authorization Already Completed", "This authorization transaction has already been processed. Please restart authorization in your AI tool or client."));
        }

        String cookieCsrf = extractCookie(request, OAUTH_CSRF_COOKIE_NAME);
        if (!oAuthService.verifyConsentCsrf(tx, csrfToken, cookieCsrf)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).contentType(MediaType.TEXT_HTML)
                    .header("Cache-Control", "no-store")
                    .header("X-Frame-Options", "DENY")
                    .header("X-Content-Type-Options", "nosniff")
                    .body(renderErrorHtml("Invalid Security Token", "This consent submission failed CSRF verification. Please restart the authorization flow from your AI tool or client."));
        }

        if (!"approve".equalsIgnoreCase(decision)) {
            oAuthService.approve(transactionId, tx.userId, false);
            String url = tx.redirectUri + "?error=access_denied&error_description=" + URLEncoder.encode("The user denied the authorization request.", StandardCharsets.UTF_8);
            if (tx.externalState != null) url += "&state=" + URLEncoder.encode(tx.externalState, StandardCharsets.UTF_8);
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header("Location", url)
                    .header("Cache-Control", "no-store")
                    .header("Referrer-Policy", "no-referrer")
                    .header("Set-Cookie", buildCsrfCookieHeader(request, "", 0))
                    .build();
        }

        UUID userId;
        String tokenForRedirect = sessionToken;

        User authenticatedUser = resolveAuthenticatedUser(request, sessionToken);
        if (authenticatedUser != null) {
            userId = authenticatedUser.getId();
        } else {
            AuthResponse authRes;
            try {
                if (googleCredential != null && !googleCredential.isBlank()) {
                    authRes = authService.loginWithGoogle(googleCredential);
                } else if (identifier != null && !identifier.isBlank() && password != null && !password.isBlank()) {
                    LoginRequest loginReq = new LoginRequest();
                    loginReq.setIdentifier(identifier);
                    loginReq.setPassword(password);
                    authRes = authService.login(loginReq);
                } else {
                    return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML)
                            .body(renderErrorHtml("Authentication Required", "Please sign in or select an account to approve authorization."));
                }
                userId = authRes.getUser().getId();
                tokenForRedirect = authRes.getToken();
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Invalid credentials";
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).contentType(MediaType.TEXT_HTML)
                        .body(renderErrorHtml("Authentication Failed", msg + ". Please go back and try again."));
            }
        }

        try {
            oAuthService.authenticateTransaction(transactionId, userId);
            Map<String, String> approved = oAuthService.approve(transactionId, userId, true);

            String code = approved.get("code");
            String state = approved.get("state");
            String targetUrl = tx.redirectUri + (tx.redirectUri.contains("?") ? "&" : "?") + "code=" + URLEncoder.encode(code, StandardCharsets.UTF_8);
            if (state != null) {
                targetUrl += "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8);
            }
            if (tx.redirectUri.startsWith("placeprep://") && tokenForRedirect != null) {
                targetUrl += "&token=" + URLEncoder.encode(tokenForRedirect, StandardCharsets.UTF_8);
            }

            return ResponseEntity.status(HttpStatus.FOUND)
                    .header("Location", targetUrl)
                    .header("Cache-Control", "no-store")
                    .header("Referrer-Policy", "no-referrer")
                    .header("Set-Cookie", buildCsrfCookieHeader(request, "", 0))
                    .build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML)
                    .body(renderErrorHtml("Authorization Error", "Failed to complete authorization: " + e.getMessage()));
        }
    }

    @PostMapping(value = "/oauth/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> token(
            HttpServletRequest req,
            @RequestParam("grant_type") String grantType,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "client_id", required = false) String clientId,
            @RequestParam(value = "redirect_uri", required = false) String redirectUri,
            @RequestParam(value = "code_verifier", required = false) String codeVerifier,
            @RequestParam(value = "resource", required = false) String resource,
            @RequestParam(value = "refresh_token", required = false) String refreshToken
    ) {
        Map<String, Object> body = oAuthService.exchange(req, grantType, code, clientId, redirectUri, codeVerifier, resource, refreshToken);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Pragma", "no-cache")
                .body(body);
    }

    @PostMapping(value = "/oauth/token", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> tokenJson(
            HttpServletRequest req,
            @RequestBody Map<String, String> body
    ) {
        Map<String, Object> resp = oAuthService.exchange(
                req,
                body.get("grant_type"),
                body.get("code"),
                body.get("client_id"),
                body.get("redirect_uri"),
                body.get("code_verifier"),
                body.get("resource"),
                body.get("refresh_token")
        );
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Pragma", "no-cache")
                .body(resp);
    }

    @PostMapping(value = "/oauth/revoke", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> revokeForm(@RequestParam(value = "token", required = false) String token) {
        oAuthService.revoke(token);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(Map.of("success", true));
    }

    @PostMapping(value = "/oauth/revoke", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> revokeJson(@RequestBody(required = false) Map<String, Object> body) {
        String token = body != null && body.get("token") instanceof String s ? s : null;
        oAuthService.revoke(token);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(Map.of("success", true));
    }

    @PostMapping(value = "/oauth/register", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> register(
            HttpServletRequest req,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Map<String, Object> resp = oAuthService.registerClient(body);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("Cache-Control", "no-store")
                .body(resp);
    }

    // Client SVGs
    private static final String SVG_CHATGPT = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="26" height="26" fill="currentColor" aria-hidden="true"><path d="M22.282 9.821a5.985 5.985 0 0 0-.516-4.91 6.046 6.046 0 0 0-6.51-2.9A6.065 6.065 0 0 0 4.981 4.18a5.985 5.985 0 0 0-3.998 2.9 6.046 6.046 0 0 0 .743 7.097 5.98 5.98 0 0 0 .51 4.911 6.051 6.051 0 0 0 6.515 2.9A5.985 5.985 0 0 0 13.26 24a6.056 6.056 0 0 0 5.772-4.206 5.99 5.99 0 0 0 3.997-2.9 6.056 6.056 0 0 0-.747-7.073zM13.26 22.43a4.476 4.476 0 0 1-2.876-1.04l.141-.081 4.779-2.758a.795.795 0 0 0 .392-.681v-6.737l2.02 1.168a.071.071 0 0 1 .038.052v5.583a4.504 4.504 0 0 1-4.494 4.494zM3.6 18.304a4.47 4.47 0 0 1-.535-3.014l.142.085 4.783 2.759a.771.771 0 0 0 .78 0l5.843-3.369v2.332a.08.08 0 0 1-.033.064l-4.83 2.79a4.5 4.5 0 0 1-6.15-1.647zm-1.258-9.67a4.466 4.466 0 0 1 2.34-1.972V12.2a.78.78 0 0 0 .388.676l5.839 3.37-2.02 1.168a.08.08 0 0 1-.073.006l-4.83-2.79a4.505 4.505 0 0 1-1.644-6.16zM18.84 10.3l-5.844-3.37 2.02-1.168a.076.076 0 0 1 .074-.006l4.83 2.79a4.508 4.508 0 0 1 1.64 6.164 4.47 4.47 0 0 1-2.332 1.972V10.98a.785.785 0 0 0-.388-.68zm2.946-2.883l-.142-.085-4.78-2.759a.775.775 0 0 0-.782 0L10.24 7.943V5.61a.08.08 0 0 1 .033-.064l4.83-2.79a4.5 4.5 0 0 1 6.683 4.661zm-12.64 4.135l-2.02-1.168a.08.08 0 0 1-.038-.057V4.747a4.5 4.5 0 0 1 7.37-3.453l-.142.08-4.779 2.758a.795.795 0 0 0-.391.681zm1.096 1.724l2.56-1.477 2.56 1.477v2.955l-2.56 1.477-2.56-1.477z"/></svg>
        """;

    private static final String SVG_CLAUDE = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="26" height="26" fill="currentColor" aria-hidden="true"><path d="M12 2a1.5 1.5 0 0 1 1.5 1.5v3.1a1.5 1.5 0 0 1-3 0V3.5A1.5 1.5 0 0 1 12 2zm6.36 3.64a1.5 1.5 0 0 1 0 2.12l-2.19 2.19a1.5 1.5 0 1 1-2.12-2.12l2.19-2.19a1.5 1.5 0 0 1 2.12 0zm3.14 7.86a1.5 1.5 0 0 1-1.5 1.5h-3.1a1.5 1.5 0 0 1 0-3h3.1a1.5 1.5 0 0 1 1.5 1.5zm-5.33 6.36a1.5 1.5 0 0 1-2.12 0l-2.19-2.19a1.5 1.5 0 1 1 2.12-2.12l2.19 2.19a1.5 1.5 0 0 1 0 2.12zm-6.67 2.14a1.5 1.5 0 0 1-1.5-1.5v-3.1a1.5 1.5 0 0 1 3 0v3.1a1.5 1.5 0 0 1-1.5 1.5zm-6.36-3.64a1.5 1.5 0 0 1 0-2.12l2.19-2.19a1.5 1.5 0 1 1 2.12 2.12l-2.19 2.19a1.5 1.5 0 0 1-2.12 0zm-2.14-6.86a1.5 1.5 0 0 1 1.5-1.5h3.1a1.5 1.5 0 0 1 0 3H3.5a1.5 1.5 0 0 1-1.5-1.5zm5.33-6.36a1.5 1.5 0 0 1 2.12 0l2.19 2.19a1.5 1.5 0 1 1-2.12 2.12l-2.19-2.19a1.5 1.5 0 0 1 0-2.12z"/></svg>
        """;

    private static final String SVG_CURSOR = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="26" height="26" fill="currentColor" aria-hidden="true"><path d="M4 2l16 11-7.5 1.5L8.5 22 4 2z"/></svg>
        """;

    private static final String SVG_POSTMAN = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="26" height="26" fill="currentColor" aria-hidden="true"><path d="M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2zm1 14.5v-5l4.5 2.5-4.5 2.5zm-2-2.5L6.5 11.5 11 9v5z"/></svg>
        """;

    private static final String SVG_DEV = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>
        """;

    private static final String SVG_GENERIC = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>
        """;

    private static final String SVG_READ_SCOPE = """
        <svg class="scope-type-icon" viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/></svg>
        """;

    private static final String SVG_WRITE_SCOPE = """
        <svg class="scope-type-icon" viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z"/></svg>
        """;
}

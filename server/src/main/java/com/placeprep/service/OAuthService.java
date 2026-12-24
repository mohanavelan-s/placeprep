package com.placeprep.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placeprep.exception.AppException;
import com.placeprep.exception.OAuthTokenException;
import com.placeprep.repository.OAuthRepository;
import com.placeprep.security.OAuthKeyProvider;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class OAuthService {

    private final OAuthRepository oAuthRepository;
    private final OAuthKeyProvider oAuthKeyProvider;
    private final ObjectMapper objectMapper;

    private static final Set<String> SUPPORTED_SCOPES = Set.of(
            "placeprep.profile.read",
            "placeprep.tasks.read",
            "placeprep.tasks.write",
            "placeprep.progress.read",
            "placeprep.all",
            "placeprep:all",
            "openid",
            "profile",
            "email",
            "offline_access",
            "user",
            "user:email"
    );

    private static final List<String> DEFAULT_SCOPES = List.of(
            "placeprep.profile.read",
            "placeprep.tasks.read"
    );

    private static final long TX_TTL_MS = 2 * 60 * 60 * 1000L; // 2 hours
    private static final long CODE_TTL_MS = 10 * 60 * 1000L; // 10 mins
    private static final long TOKEN_TTL_MS = 60 * 60 * 1000L; // 1 hour
    private static final long REFRESH_TOKEN_TTL_MS = 30L * 24 * 60 * 60 * 1000L; // 30 days
    private static final Set<String> ALLOWED_DCR_GRANTS = Set.of("authorization_code", "refresh_token");
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "[::1]", "0.0.0.0");

    private static final Pattern PKCE_CHALLENGE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{43,128}$");

    @Value("${placeprep.mcp.public-url:${placeprep.oauth.public-url:${MCP_PUBLIC_URL:}}}")
    private String configuredPublicUrl;

    @Value("${placeprep.mcp.oauth-issuer:${placeprep.oauth.issuer:${OAUTH_ISSUER:}}}")
    private String configuredIssuer;

    @Value("${placeprep.mcp.oauth-resource:${placeprep.oauth.resource:${OAUTH_RESOURCE:}}}")
    private String configuredResource;

    @Value("${placeprep.mcp.oauth-clients:${OAUTH_CLIENTS:}}")
    private String configuredClientsJson;

    public OAuthService(OAuthRepository oAuthRepository, OAuthKeyProvider oAuthKeyProvider, ObjectMapper objectMapper) {
        this.oAuthRepository = oAuthRepository;
        this.oAuthKeyProvider = oAuthKeyProvider;
        this.objectMapper = objectMapper;
    }

    public Set<String> getSupportedScopes() {
        return SUPPORTED_SCOPES;
    }

    public Map<String, Object> getJwks() {
        return oAuthKeyProvider.getJwks();
    }

    public String getPublicBaseUrl(HttpServletRequest req) {
        if (configuredPublicUrl != null && !configuredPublicUrl.isBlank()) {
            return configuredPublicUrl.replaceAll("/$", "");
        }
        String proto = req.getHeader("x-forwarded-proto");
        if (proto != null && !proto.isBlank()) {
            if (proto.contains(",")) proto = proto.split(",")[0].trim();
        } else {
            proto = req.getScheme();
        }

        String host = req.getHeader("x-forwarded-host");
        if (host != null && !host.isBlank()) {
            if (host.contains(",")) host = host.split(",")[0].trim();
        } else {
            host = req.getHeader("host");
        }

        if (host == null || host.isBlank()) {
            host = "localhost:5000";
        }
        return proto + "://" + host;
    }

    public String getIssuer(HttpServletRequest req) {
        if (configuredIssuer != null && !configuredIssuer.isBlank()) {
            return configuredIssuer.replaceAll("/$", "");
        }
        return getPublicBaseUrl(req);
    }

    public String getResource(HttpServletRequest req) {
        if (configuredResource != null && !configuredResource.isBlank()) {
            return configuredResource.replaceAll("/$", "");
        }
        return getPublicBaseUrl(req) + "/mcp";
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public static String sha256Base64Url(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Set<String>> parseConfiguredClients() {
        if (configuredClientsJson == null || configuredClientsJson.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            List<Map<String, Object>> list = objectMapper.readValue(configuredClientsJson, List.class);
            Map<String, Set<String>> map = new HashMap<>();
            for (Map<String, Object> item : list) {
                String cId = (String) item.get("clientId");
                List<String> uris = (List<String>) item.get("redirectUris");
                if (cId != null && uris != null) {
                    map.put(cId, new HashSet<>(uris));
                }
            }
            return map;
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private URI parseStrictUri(String rawUri, String fieldName) {
        if (rawUri == null || rawUri.isBlank()) {
            throw new AppException("Missing " + fieldName + ".", HttpStatus.BAD_REQUEST);
        }
        URI uri;
        try {
            uri = URI.create(rawUri.trim());
        } catch (Exception e) {
            throw new AppException("Invalid " + fieldName + " syntax.", HttpStatus.BAD_REQUEST);
        }
        if (uri.getScheme() == null || uri.getRawFragment() != null || uri.getRawUserInfo() != null) {
            throw new AppException("Invalid " + fieldName + ": fragments and userinfo are not permitted.", HttpStatus.BAD_REQUEST);
        }
        return uri;
    }

    private boolean isLoopbackHost(String host) {
        if (host == null || host.isBlank()) return false;
        String lower = host.toLowerCase(Locale.ROOT);
        return LOOPBACK_HOSTS.contains(lower) || lower.endsWith(".localhost");
    }

    private void validateExternalHttpsRedirectUri(String redirectUri) {
        URI uri = parseStrictUri(redirectUri, "redirect_uri");
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new AppException("Invalid OAuth client or redirect URI. HTTPS redirect URI required.", HttpStatus.BAD_REQUEST);
        }
        if (isLoopbackHost(uri.getHost())) {
            throw new AppException("Localhost redirect URIs are not permitted for external OAuth clients in production.", HttpStatus.BAD_REQUEST);
        }
    }

    public void validateClient(String clientId, String redirectUri) {
        if (clientId == null || clientId.isBlank() || redirectUri == null || redirectUri.isBlank()) {
            throw new AppException("Missing client_id or redirect_uri.", HttpStatus.BAD_REQUEST);
        }
        if (clientId.length() > 255) {
            throw new AppException("Invalid client_id length.", HttpStatus.BAD_REQUEST);
        }

        // Check configured clients JSON allowlist first
        Map<String, Set<String>> allowedMap = parseConfiguredClients();
        if (allowedMap.containsKey(clientId)) {
            Set<String> allowedUris = allowedMap.get(clientId);
            if (allowedUris.contains(redirectUri)) {
                return;
            }
            throw new AppException("Redirect URI is not allowed for client.", HttpStatus.BAD_REQUEST);
        }

        // Predefined local development client
        if ("local-mcp-test".equals(clientId)) {
            List<String> allowed = List.of(
                    "http://127.0.0.1:3000/oauth/callback",
                    "http://localhost:3000/oauth/callback",
                    "https://oauth.pstmn.io/v1/callback"
            );
            if (allowed.contains(redirectUri)) return;
            throw new AppException("Redirect URI is not allowed for local-mcp-test.", HttpStatus.BAD_REQUEST);
        }

        // Native PlacePrep Android app deep-link scheme
        if ("placeprep-mobile-app".equals(clientId)) {
            URI uri = parseStrictUri(redirectUri, "redirect_uri");
            if ("placeprep".equalsIgnoreCase(uri.getScheme())
                    && "oauth".equalsIgnoreCase(uri.getHost())
                    && "/callback".equals(uri.getPath())) {
                return;
            }
            throw new AppException("Redirect URI is not allowed for placeprep-mobile-app.", HttpStatus.BAD_REQUEST);
        }

        // Persisted RFC 7591 dynamically registered client — require exact registered redirect URI match
        Optional<OAuthRepository.OAuthClient> dcrClient = oAuthRepository.findClientById(clientId);
        if (dcrClient.isPresent()) {
            List<String> registered = dcrClient.get().redirectUris;
            if (registered != null && registered.contains(redirectUri)) {
                return;
            }
            throw new AppException("Redirect URI is not registered for this client_id.", HttpStatus.BAD_REQUEST);
        }

        // External non-DCR clients (e.g. CIMD / pre-verified AI platforms) must use strict HTTPS non-loopback URIs
        validateExternalHttpsRedirectUri(redirectUri);
    }

    public Map<String, Object> registerClient(Map<String, Object> req) {
        if (req == null) {
            throw new AppException("Registration request body is required.", HttpStatus.BAD_REQUEST);
        }

        Object rawRedirectUris = req.get("redirect_uris");
        if (!(rawRedirectUris instanceof List<?> uriList) || uriList.isEmpty()) {
            throw new AppException("redirect_uris must be a non-empty array of HTTPS URIs.", HttpStatus.BAD_REQUEST);
        }
        if (uriList.size() > 10) {
            throw new AppException("A maximum of 10 redirect_uris may be registered per client.", HttpStatus.BAD_REQUEST);
        }
        List<String> validatedUris = new ArrayList<>();
        for (Object item : uriList) {
            if (!(item instanceof String s) || s.isBlank()) {
                throw new AppException("Each redirect_uri must be a non-empty string.", HttpStatus.BAD_REQUEST);
            }
            String trimmed = s.trim();
            validateExternalHttpsRedirectUri(trimmed);
            if (!validatedUris.contains(trimmed)) {
                validatedUris.add(trimmed);
            }
        }

        String authMethod = "none";
        if (req.get("token_endpoint_auth_method") instanceof String m && !m.isBlank()) {
            if (!"none".equals(m.trim())) {
                throw new AppException("Only public PKCE clients (token_endpoint_auth_method='none') are supported.", HttpStatus.BAD_REQUEST);
            }
        }

        List<String> grantTypes = new ArrayList<>();
        if (req.get("grant_types") instanceof List<?> gList && !gList.isEmpty()) {
            for (Object g : gList) {
                if (!(g instanceof String gs) || !ALLOWED_DCR_GRANTS.contains(gs.trim())) {
                    throw new AppException("Unsupported grant_type in client registration. Allowed: authorization_code, refresh_token.", HttpStatus.BAD_REQUEST);
                }
                if (!grantTypes.contains(gs.trim())) grantTypes.add(gs.trim());
            }
        } else {
            grantTypes = List.of("authorization_code", "refresh_token");
        }

        List<String> responseTypes = new ArrayList<>();
        if (req.get("response_types") instanceof List<?> rList && !rList.isEmpty()) {
            for (Object r : rList) {
                if (!(r instanceof String rs) || !"code".equals(rs.trim())) {
                    throw new AppException("Unsupported response_type in client registration. Allowed: code.", HttpStatus.BAD_REQUEST);
                }
                if (!responseTypes.contains("code")) responseTypes.add("code");
            }
        } else {
            responseTypes = List.of("code");
        }

        String clientName = null;
        if (req.get("client_name") instanceof String n && !n.isBlank()) {
            clientName = n.trim();
            if (clientName.length() > 120) clientName = clientName.substring(0, 120);
        }

        String clientUri = null;
        if (req.get("client_uri") instanceof String cu && !cu.isBlank()) {
            URI parsed = parseStrictUri(cu.trim(), "client_uri");
            if (!"https".equalsIgnoreCase(parsed.getScheme())) {
                throw new AppException("client_uri must use HTTPS.", HttpStatus.BAD_REQUEST);
            }
            clientUri = parsed.toString();
        }

        String logoUri = null;
        if (req.get("logo_uri") instanceof String lu && !lu.isBlank()) {
            URI parsed = parseStrictUri(lu.trim(), "logo_uri");
            if (!"https".equalsIgnoreCase(parsed.getScheme())) {
                throw new AppException("logo_uri must use HTTPS.", HttpStatus.BAD_REQUEST);
            }
            logoUri = parsed.toString();
        }

        String scope = null;
        if (req.get("scope") instanceof String sc && !sc.isBlank()) {
            scope = String.join(" ", parseScopes(sc));
        }

        String clientId = "pp-dcr-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        long issuedAt = Instant.now().getEpochSecond();

        oAuthRepository.insertClient(
                clientId, clientName, validatedUris, grantTypes, responseTypes, authMethod, scope, clientUri, logoUri
        );

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("client_id", clientId);
        resp.put("client_id_issued_at", issuedAt);
        if (clientName != null) resp.put("client_name", clientName);
        resp.put("redirect_uris", validatedUris);
        resp.put("grant_types", grantTypes);
        resp.put("response_types", responseTypes);
        resp.put("token_endpoint_auth_method", authMethod);
        if (scope != null) resp.put("scope", scope);
        if (clientUri != null) resp.put("client_uri", clientUri);
        if (logoUri != null) resp.put("logo_uri", logoUri);
        return resp;
    }

    public Optional<OAuthRepository.OAuthClient> findRegisteredClient(String clientId) {
        if (clientId == null || clientId.isBlank()) return Optional.empty();
        return oAuthRepository.findClientById(clientId);
    }

    public List<String> parseScopes(String scopeParam) {
        if (scopeParam == null || scopeParam.isBlank()) {
            return DEFAULT_SCOPES;
        }
        String[] parts = scopeParam.trim().split("[\\s,]+");
        List<String> res = new ArrayList<>();
        for (String p : parts) {
            String clean = p.trim();
            if (clean.isEmpty()) {
                continue;
            }
            if (SUPPORTED_SCOPES.contains(clean) && !res.contains(clean)) {
                res.add(clean);
            }
        }
        return res.isEmpty() ? DEFAULT_SCOPES : res;
    }

    public OAuthRepository.Transaction begin(
            HttpServletRequest req,
            String responseType,
            String clientId,
            String redirectUri,
            String state,
            String codeChallenge,
            String codeChallengeMethod,
            String resource
    ) {
        if (!"code".equals(responseType)) {
            throw new AppException("Unsupported response_type. Must be \"code\".", HttpStatus.BAD_REQUEST);
        }
        if (clientId == null || redirectUri == null || state == null) {
            throw new AppException("Missing required OAuth parameter: client_id, redirect_uri, or state.", HttpStatus.BAD_REQUEST);
        }

        validateClient(clientId, redirectUri);

        if (codeChallenge == null || !PKCE_CHALLENGE_PATTERN.matcher(codeChallenge).matches() || !"S256".equals(codeChallengeMethod)) {
            throw new AppException("PKCE code_challenge with method S256 is required.", HttpStatus.BAD_REQUEST);
        }

        String expectedResource = getResource(req);
        if (resource != null && !resource.replaceAll("/$", "").equals(expectedResource)) {
            throw new AppException("Requested resource \"" + resource + "\" does not match server resource \"" + expectedResource + "\".", HttpStatus.BAD_REQUEST);
        }

        UUID id = UUID.randomUUID();
        List<String> scopes = parseScopes(req.getParameter("scope"));
        Instant expiresAt = Instant.now().plusMillis(TX_TTL_MS);
        byte[] csrfBytes = new byte[32];
        new SecureRandom().nextBytes(csrfBytes);
        String rawCsrfToken = Base64.getUrlEncoder().withoutPadding().encodeToString(csrfBytes);
        String csrfTokenHash = sha256Hex(rawCsrfToken);

        oAuthRepository.insertTransaction(
                id, clientId, redirectUri, scopes, expectedResource, codeChallenge, state, csrfTokenHash, expiresAt
        );

        OAuthRepository.Transaction tx = oAuthRepository.findTransactionById(id).orElseThrow();
        tx.rawCsrfToken = rawCsrfToken;
        return tx;
    }

    public boolean verifyConsentCsrf(OAuthRepository.Transaction tx, String submittedCsrfToken, String cookieCsrfToken) {
        if (tx == null || tx.csrfTokenHash == null || tx.csrfTokenHash.isBlank()) {
            return false;
        }
        if (submittedCsrfToken == null || submittedCsrfToken.isBlank()) {
            return false;
        }
        String submittedTrimmed = submittedCsrfToken.trim();
        String expectedHash = tx.csrfTokenHash.trim();
        String submittedHash = sha256Hex(submittedTrimmed);
        boolean dbMatch = MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.US_ASCII),
                submittedHash.getBytes(StandardCharsets.US_ASCII)
        );
        if (!dbMatch) {
            return false;
        }
        // Defense in depth: when the browser also returned the HttpOnly transaction-binding cookie,
        // require it to match the submitted form token as well. Opaque-origin webviews that strip
        // cookies still pass via the mandatory 256-bit DB-bound form token above.
        if (cookieCsrfToken != null && !cookieCsrfToken.isBlank()) {
            return MessageDigest.isEqual(
                    cookieCsrfToken.trim().getBytes(StandardCharsets.UTF_8),
                    submittedTrimmed.getBytes(StandardCharsets.UTF_8)
            );
        }
        return true;
    }

    public OAuthRepository.Transaction getTransaction(UUID id) {
        OAuthRepository.Transaction tx = oAuthRepository.findTransactionById(id)
                .orElseThrow(() -> new AppException("Authorization transaction has expired or is invalid.", HttpStatus.BAD_REQUEST));

        if (tx.expiresAt.isBefore(Instant.now())) {
            throw new AppException("Authorization transaction has expired or is invalid.", HttpStatus.BAD_REQUEST);
        }
        return tx;
    }

    public void authenticateTransaction(UUID txId, UUID userId) {
        boolean ok = oAuthRepository.authenticateTransaction(txId, userId);
        if (!ok) {
            throw new AppException("Authorization transaction is expired or in an invalid state.", HttpStatus.BAD_REQUEST);
        }
    }

    public Map<String, String> approve(UUID txId, UUID userId, boolean approved) {
        OAuthRepository.Transaction tx = getTransaction(txId);

        if (!"pending_authentication".equals(tx.status) && !"pending_consent".equals(tx.status)) {
            throw new AppException("Authorization transaction has already been completed.", HttpStatus.BAD_REQUEST);
        }

        if (!approved) {
            if (!oAuthRepository.completeTransactionIfPending(txId, "rejected")) {
                throw new AppException("Authorization transaction has already been completed.", HttpStatus.BAD_REQUEST);
            }
            return Map.of("rejected", "true", "redirectUri", tx.redirectUri, "state", tx.externalState);
        }

        // Atomically claim the transaction before minting an authorization code to prevent TOCTOU replay races
        if (!oAuthRepository.completeTransactionIfPending(txId, "code_issued")) {
            throw new AppException("Authorization transaction has already been completed.", HttpStatus.BAD_REQUEST);
        }

        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        UUID codeId = UUID.randomUUID();
        Instant codeExpiresAt = Instant.now().plusMillis(CODE_TTL_MS);

        oAuthRepository.insertAuthCode(
                codeId, txId, sha256Hex(code), userId, tx.clientId, tx.redirectUri, tx.resource, tx.scopes, tx.codeChallenge, codeExpiresAt
        );

        return Map.of("code", code, "redirectUri", tx.redirectUri, "state", tx.externalState);
    }

    private String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private Map<String, Object> issueTokenPair(
            HttpServletRequest req,
            UUID userId,
            String clientId,
            String resource,
            List<String> scopes
    ) {
        UUID tokenId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusMillis(TOKEN_TTL_MS);
        String issuer = getIssuer(req);
        String scopeStr = String.join(" ", scopes);

        String accessToken = oAuthKeyProvider.signToken(
                issuer,
                userId.toString(),
                resource,
                clientId,
                scopeStr,
                tokenId.toString(),
                TOKEN_TTL_MS
        );

        oAuthRepository.insertAccessToken(
                tokenId,
                sha256Hex(accessToken),
                userId,
                clientId,
                resource,
                scopes,
                expiresAt
        );

        String refreshToken = generateOpaqueRefreshToken();
        oAuthRepository.insertRefreshToken(
                UUID.randomUUID(),
                sha256Hex(refreshToken),
                tokenId,
                userId,
                clientId,
                resource,
                scopes,
                Instant.now().plusMillis(REFRESH_TOKEN_TTL_MS)
        );

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("access_token", accessToken);
        resp.put("refresh_token", refreshToken);
        resp.put("token_type", "Bearer");
        resp.put("expires_in", TOKEN_TTL_MS / 1000);
        resp.put("scope", scopeStr);
        return resp;
    }

    public Map<String, Object> exchange(
            HttpServletRequest req,
            String grantType,
            String code,
            String clientId,
            String redirectUri,
            String codeVerifier,
            String resource
    ) {
        return exchange(req, grantType, code, clientId, redirectUri, codeVerifier, resource, null);
    }

    public Map<String, Object> exchange(
            HttpServletRequest req,
            String grantType,
            String code,
            String clientId,
            String redirectUri,
            String codeVerifier,
            String resource,
            String refreshToken
    ) {
        if ("refresh_token".equals(grantType)) {
            return exchangeRefreshToken(req, clientId, refreshToken, resource);
        }
        if (!"authorization_code".equals(grantType)) {
            throw new OAuthTokenException(
                    "unsupported_grant_type",
                    "Unsupported grant_type. Allowed values: authorization_code, refresh_token.",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (code == null || code.isBlank() || clientId == null || clientId.isBlank()
                || redirectUri == null || redirectUri.isBlank() || codeVerifier == null || codeVerifier.isBlank()) {
            throw new OAuthTokenException(
                    "invalid_request",
                    "Token request is missing required parameters (code, client_id, redirect_uri, code_verifier).",
                    HttpStatus.BAD_REQUEST
            );
        }

        try {
            validateClient(clientId, redirectUri);
        } catch (AppException e) {
            throw new OAuthTokenException("invalid_client", e.getMessage(), HttpStatus.BAD_REQUEST);
        }

        String verifierHash = sha256Base64Url(codeVerifier);

        OAuthRepository.AuthCode authCode = oAuthRepository.findAuthCodeByHash(sha256Hex(code))
                .orElseThrow(() -> new OAuthTokenException("invalid_grant", "Authorization code is invalid.", HttpStatus.BAD_REQUEST));

        if (authCode.usedAt != null) {
            throw new OAuthTokenException("invalid_grant", "Authorization code has already been used.", HttpStatus.BAD_REQUEST);
        }
        if (authCode.expiresAt.isBefore(Instant.now())) {
            throw new OAuthTokenException("invalid_grant", "Authorization code has expired.", HttpStatus.BAD_REQUEST);
        }
        if (!clientId.equals(authCode.clientId) || !redirectUri.equals(authCode.redirectUri)) {
            throw new OAuthTokenException("invalid_grant", "Client ID or redirect URI does not match authorization code.", HttpStatus.BAD_REQUEST);
        }
        if (resource != null && !resource.isBlank() && !resource.replaceAll("/$", "").equals(authCode.resource)) {
            throw new OAuthTokenException("invalid_target", "Target resource does not match authorized resource.", HttpStatus.BAD_REQUEST);
        }

        if (!MessageDigest.isEqual(
                authCode.codeChallenge.getBytes(StandardCharsets.US_ASCII),
                verifierHash.getBytes(StandardCharsets.US_ASCII))) {
            throw new OAuthTokenException("invalid_grant", "PKCE verification failed: invalid code_verifier.", HttpStatus.BAD_REQUEST);
        }

        // Mark code used
        oAuthRepository.markAuthCodeUsed(authCode.id);

        return issueTokenPair(req, authCode.userId, authCode.clientId, authCode.resource, authCode.scopes);
    }

    private Map<String, Object> exchangeRefreshToken(
            HttpServletRequest req,
            String clientId,
            String rawRefreshToken,
            String resource
    ) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new OAuthTokenException("invalid_request", "Missing refresh_token parameter.", HttpStatus.BAD_REQUEST);
        }

        String tokenHash = sha256Hex(rawRefreshToken.trim());
        OAuthRepository.RefreshToken stored = oAuthRepository.findRefreshTokenByHash(tokenHash)
                .orElseThrow(() -> new OAuthTokenException("invalid_grant", "Refresh token is invalid.", HttpStatus.BAD_REQUEST));

        if (clientId != null && !clientId.isBlank() && !clientId.equals(stored.clientId)) {
            throw new OAuthTokenException("invalid_grant", "Refresh token does not belong to this client.", HttpStatus.BAD_REQUEST);
        }
        if (stored.rotatedAt != null) {
            // Replay detection: revoke all active refresh tokens for this user + client
            oAuthRepository.revokeAllRefreshTokensForClient(stored.userId, stored.clientId);
            throw new OAuthTokenException("invalid_grant", "Refresh token has already been rotated. Please re-authorize.", HttpStatus.BAD_REQUEST);
        }
        if (stored.revokedAt != null) {
            throw new OAuthTokenException("invalid_grant", "Refresh token has been revoked.", HttpStatus.BAD_REQUEST);
        }
        if (stored.expiresAt == null || stored.expiresAt.isBefore(Instant.now())) {
            throw new OAuthTokenException("invalid_grant", "Refresh token has expired.", HttpStatus.BAD_REQUEST);
        }
        if (resource != null && !resource.isBlank() && !resource.replaceAll("/$", "").equals(stored.resource)) {
            throw new OAuthTokenException("invalid_target", "Target resource does not match authorized resource.", HttpStatus.BAD_REQUEST);
        }

        if (!oAuthRepository.markRefreshTokenRotated(stored.id)) {
            oAuthRepository.revokeAllRefreshTokensForClient(stored.userId, stored.clientId);
            throw new OAuthTokenException("invalid_grant", "Refresh token could not be rotated.", HttpStatus.BAD_REQUEST);
        }
        if (stored.accessTokenId != null) {
            oAuthRepository.revokeAccessTokenById(stored.accessTokenId);
        }

        return issueTokenPair(req, stored.userId, stored.clientId, stored.resource, stored.scopes);
    }

    public static class OAuthPrincipal {
        public UUID userId;
        public String clientId;
        public List<String> scopes;
        public String resource;
        public UUID tokenId;
    }

    public OAuthPrincipal resolvePrincipal(String token, String expectedResource) {
        if (token == null || token.isBlank()) return null;

        try {
            Claims claims = oAuthKeyProvider.verifyToken(token);

            // Audience check
            Set<String> audiences = claims.getAudience();
            boolean audMatch = audiences != null && audiences.stream()
                    .anyMatch(a -> a.replaceAll("/$", "").equals(expectedResource.replaceAll("/$", "")));
            if (!audMatch) {
                return null;
            }

            UUID tokenId = claims.getId() != null ? UUID.fromString(claims.getId()) : null;
            String tokenHash = sha256Hex(token);

            Optional<OAuthRepository.AccessToken> stored = oAuthRepository.findAccessToken(tokenId, tokenHash);
            if (stored.isEmpty()) return null;

            OAuthRepository.AccessToken row = stored.get();
            OAuthPrincipal p = new OAuthPrincipal();
            p.userId = row.userId;
            p.clientId = row.clientId;
            p.scopes = row.scopes;
            p.resource = row.resource;
            p.tokenId = row.id;

            return p;
        } catch (Exception e) {
            return null;
        }
    }

    public void revoke(String token) {
        if (token == null || token.isBlank()) return;
        try {
            String trimmed = token.trim();
            String tokenHash = sha256Hex(trimmed);
            UUID tokenId = null;
            try {
                Claims claims = oAuthKeyProvider.verifyToken(trimmed);
                if (claims.getId() != null) tokenId = UUID.fromString(claims.getId());
            } catch (Exception ignored) {}

            // Revoke as access token + linked refresh token(s)
            oAuthRepository.revokeAccessToken(tokenId, tokenHash);
            if (tokenId != null) {
                oAuthRepository.revokeRefreshTokensByAccessTokenId(tokenId);
            }
            // Also revoke if caller passed an opaque refresh token
            Optional<OAuthRepository.RefreshToken> rt = oAuthRepository.findRefreshTokenByHash(tokenHash);
            if (rt.isPresent()) {
                oAuthRepository.revokeRefreshTokenByHash(tokenHash);
                if (rt.get().accessTokenId != null) {
                    oAuthRepository.revokeAccessTokenById(rt.get().accessTokenId);
                }
            }
        } catch (Exception ignored) {}
    }
}

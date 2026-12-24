# PlacePrep MCP — Technical Audit, Compatibility & Security Report

**Date:** 2026-12-24  
**Branch:** `feat/mcp-directory-readiness` (branched from `origin/main` `e5e359d`)  
**Production MCP Endpoint:** `https://placeprep-production-cc7278c1.up.railway.app/mcp`  
**OAuth Authorization Server:** `https://placeprep-production-cc7278c1.up.railway.app`  
**Registry Listing:** `in.mvdev/placeprep` v`1.0.0` (`active`)  
**Domain Ownership File:** `https://mvdev.in/.well-known/mcp-registry-auth` (`HTTP 200`, `66` bytes)

> **Important status distinction:** MCP Registry publication (`in.mvdev/placeprep@1.0.0`) is complete and active. **Public listing in the OpenAI ChatGPT App Directory and Anthropic Claude Connectors Directory is NOT yet complete** — both require deploying this branch to production, completing publisher/domain verification, providing reviewer test credentials, and submitting through each directory portal.

---

## 1. Confirmed Working (Verified on Live Production Before This Branch)

- `GET /api/health` → `HTTP 200`
- `GET /.well-known/oauth-protected-resource` and `/.well-known/oauth-protected-resource/mcp` → `HTTP 200`, RFC 9728 metadata matching `https://placeprep-production-cc7278c1.up.railway.app/mcp`
- `GET /.well-known/oauth-authorization-server` and `/.well-known/openid-configuration` → `HTTP 200`, PKCE `S256`, `/oauth/register`, `/oauth/revoke`, `/oauth/jwks`
- `GET /oauth/jwks` and `/.well-known/jwks.json` → `HTTP 200`, RS256 public key (`kid: placeprep-oauth-key-1`)
- `POST /mcp` (unauthenticated) → `HTTP 401`, `WWW-Authenticate: Bearer resource_metadata=...`, JSON-RPC `-32001`
- `POST /mcp` (invalid Bearer token + `MCP-Protocol-Version: 2025-11-25`) → `HTTP 401`, `WWW-Authenticate: Bearer error="invalid_token" ...`
- `POST /mcp` (untrusted `Origin: https://evil.example.com`) → `HTTP 403`
- Internal HS256 web JWTs rejected at `/mcp` (strict separation from RS256 OAuth tokens)
- Per-tool scope enforcement (`hasToolScope`) and per-user data isolation on all 19 tools
- `https://mvdev.in/.well-known/mcp-registry-auth` → `HTTP 200` (`66` bytes)

---

## 2. Defects & Security Risks Found — and Fixes Implemented in This Branch

| ID | Severity | Finding (Original `main`) | Status on `feat/mcp-directory-readiness` | Files Changed |
| --- | --- | --- | --- | --- |
| SEC-01 | **Critical** | Reflected XSS in `OAuthController.authorize()` and `renderErrorHtml()`: unescaped `client_id`, `client.name`, `client.host`, `redirect_uri`, `userName`, `userEmail`, `sessionToken`, `rawScope`, and error messages interpolated directly into HTML | **Fixed** — HTML-escaped all placeholders via `HtmlUtils.htmlEscape(..., "UTF-8")`; added `Referrer-Policy: no-referrer`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and `Cache-Control: no-store` | `OAuthController.java` |
| SEC-02 | **High** | `OAuthService.parseScopes()` accepted arbitrary untrusted scope strings verbatim | **Fixed** — strict allowlist matching `SUPPORTED_SCOPES` only | `OAuthService.java` |
| SEC-03 | **High** | Broken Dynamic Client Registration (`POST /oauth/register`): hardcoded `"chatgpt-"` prefix, echoed arbitrary body, did not validate HTTPS `redirect_uris`, did not persist registered clients | **Fixed** — RFC 7591 validation, HTTPS non-loopback `redirect_uris`, neutral `pp-dcr-*` ID, persisted in new `oauth_clients` table, exact `redirect_uri` check on authorize/token | `PlacePrepSchemaMigration.java`, `test-schema.sql`, `OAuthRepository.java`, `OAuthService.java`, `OAuthController.java` |
| SEC-04 | **High** | Permissive `validateClient()` accepted any `https://` URI with naive `.contains("localhost")` check and did not reject fragments/userinfo | **Fixed** — strict `java.net.URI` parsing rejecting fragments/userinfo/loopback; exact match for DB-registered DCR clients and `placeprep-mobile-app` | `OAuthService.java` |
| SEC-05 | **High** | Missing `refresh_token` grant despite advertising `offline_access` (1h access tokens broke long-lived connectors) | **Fixed** — added `oauth_refresh_tokens` table, SHA-256 hashed opaque refresh tokens (30-day TTL), single-use rotation, replay detection (revokes all client refresh tokens), full `/oauth/revoke` coverage, advertised in discovery | `PlacePrepSchemaMigration.java`, `test-schema.sql`, `OAuthRepository.java`, `OAuthService.java`, `OAuthController.java` |
| SEC-06 | **Medium** | Overly broad CORS wildcard `https://*.vercel.app` with `allowCredentials(true)` | **Fixed** — narrowed to explicit PlacePrep origins (`https://placeprep-nine.vercel.app`, `https://placeprep.vercel.app`, `mvdev.in`, `*.mvdev.in`, localhost dev, `CLIENT_URLS`); exposed `MCP-Protocol-Version` | `SecurityConfig.java` |
| SEC-07 | **Medium** | No rate limiting on `/oauth/*` or `/mcp` | **Fixed** — added `McpOAuthRateLimitFilter` (in-memory sliding window per IP/bucket returning `429` + `Retry-After`) | `McpOAuthRateLimitFilter.java` |
| SEC-08 | **Medium** | Consent replay possible when transaction already `code_issued`/`rejected`; `/oauth/token` returned non-RFC-6749 error JSON | **Fixed** — transaction status guard in `approve()`; added `OAuthTokenException` returning RFC 6749 `{error, error_description}` with `Cache-Control: no-store` | `OAuthService.java`, `OAuthTokenException.java`, `GlobalExceptionHandler.java`, `OAuthController.java` |
| SEC-09 | **Medium** | `/oauth/revoke` only supported query/form `@RequestParam("token")`, not JSON bodies | **Fixed** — handles both `application/x-www-form-urlencoded` and `application/json`, returns `200 OK` per RFC 7009 | `OAuthController.java` |
| SEC-10 | **Low** | `session_token` passed via URL query param on `/oauth/authorize` for web auto-session | **Documented (preserved for mobile/web compatibility)** — now HTML-escaped and paired with `Referrer-Policy: no-referrer`; consider migrating to `HttpOnly` cookie session in a future pass | `OAuthController.java` |
| MCP-01 | **High (Directory Blocker)** | All 19 tools lacked `title` and MCP `annotations` (`readOnlyHint`, `destructiveHint`, `idempotentHint`, `openWorldHint`) | **Fixed** — added `title`, `maxLength`/`maxItems` schema bounds, and all 4 boolean hints to every tool; cleaned delete descriptions | `McpController.java` |
| MCP-02 | **High (Spec Defect)** | `McpController` restricted `produces = MediaType.APPLICATION_JSON_VALUE`, causing `GET /mcp` and `POST /mcp` with `Accept: text/event-stream` to return `401` **without `WWW-Authenticate`** (verified live on production) | **Fixed** — removed restrictive `produces`; explicitly sets `Content-Type: application/json` on JSON responses | `McpController.java` |
| MCP-03 | **Medium** | Hardcoded `protocolVersion: "2024-11-05"`, missing `MCP-Protocol-Version` header validation, missing `405` for authenticated `GET`/`DELETE`, raw exception message leak, no batch rejection, no bulk cap | **Fixed** — negotiates `2025-11-25`, `2025-06-18`, `2025-03-26`, `2024-11-05`; validates `MCP-Protocol-Version` header (`400` on unsupported); `405` + `Allow` for authenticated `GET`/`DELETE`; `-32700` on bad JSON; `-32600` on batch array; `MAX_BULK_IDS = 50`; sanitized error messages | `McpController.java` |
| DIR-01 | **High (Directory Blocker)** | `/privacy`, `/terms`, `/support` on `placeprep-nine.vercel.app` fell back to SPA redirect to `/` (false-positive HTTP 200) | **Fixed** — created public `PrivacyPolicyPage`, `TermsOfServicePage`, `SupportPage` with `PublicLegalLayout`, wired in both auth/unauth `<Routes>`, linked from `LandingPage` footer | `src/components/PublicLegalLayout.tsx`, `src/pages/{PrivacyPolicyPage,TermsOfServicePage,SupportPage}.tsx`, `src/App.tsx`, `src/pages/LandingPage.tsx` |
| DIR-02 | **High (ChatGPT Blocker)** | `/.well-known/openai-apps-challenge` returned `404` | **Fixed (code ready)** — serves `200 text/plain` when `OPENAI_APPS_CHALLENGE_TOKEN` env var is set; returns `404` when unset | `OAuthController.java`, `application.yml` |
| DIR-03 | **High (Directory Blocker)** | `/docs/mcp/tools.md` (advertised in RFC 9728 `resource_documentation`) returned `401` | **Fixed** — added static Markdown reference at `server/src/main/resources/static/docs/mcp/tools.md` and permitted `/docs/mcp/**` in `SecurityConfig` | `static/docs/mcp/tools.md`, `SecurityConfig.java` |

---

## 3. Protocol & Directory Compatibility Matrix

| Requirement | MCP Streamable HTTP | OpenAI ChatGPT App Directory | Anthropic Claude Connectors |
| --- | :---: | :---: | :---: |
| HTTPS endpoint on port 443 | ✅ Live | ✅ Live | ✅ Live |
| Unauthenticated `401` + `WWW-Authenticate` (including `Accept: text/event-stream`) | ✅ Fixed in branch (pending deploy) | ✅ Fixed in branch | ✅ Fixed in branch |
| `initialize` version negotiation (`2025-11-25` / `2025-06-18` / `2025-03-26` / `2024-11-05`) | ✅ Fixed in branch | ✅ Fixed in branch | ✅ Fixed in branch |
| RFC 9728 Protected Resource Metadata + RFC 8414 AS Metadata | ✅ Live | ✅ Live | ✅ Live |
| OAuth 2.1 Authorization Code + PKCE `S256` | ✅ Live | ✅ Live | ✅ Live |
| RFC 7591 Dynamic Client Registration (persisted + exact redirect check) | ✅ Fixed in branch | ✅ Fixed in branch | ✅ Fixed in branch |
| Refresh Token Rotation (`offline_access`) | ✅ Fixed in branch | ✅ Fixed in branch | ✅ Fixed in branch |
| Tool Annotations (`title`, `readOnlyHint`, `destructiveHint`, `idempotentHint`, `openWorldHint`) | ✅ Fixed in branch | ✅ Fixed in branch | ✅ Fixed in branch |
| Public Privacy Policy, Terms of Service, Support pages | N/A | ✅ Fixed in branch (pending deploy) | ✅ Fixed in branch (pending deploy) |
| Public MCP Tool Docs (`/docs/mcp/tools.md`) | Recommended | ✅ Fixed in branch | ✅ Fixed in branch |
| Domain verification `/.well-known/openai-apps-challenge` | N/A | ⏳ Code ready; needs token env var | N/A |
| Persistent RSA signing key (`OAUTH_PRIVATE_KEY_PEM`) | Required for zero-downtime restarts | ⏳ Operator must verify in Railway | ⏳ Operator must verify in Railway |
| Dedicated reviewer test account (no OTP/MFA) | N/A | ⏳ Manual publisher step | ⏳ Manual publisher step |

---

## 4. Remaining Optional Improvements

1. **Tool surface size review (19 tools):** Both OpenAI and Anthropic review guidelines favor compact, high-signal tool sets. All 19 tools are preserved here for backwards compatibility with existing clients and `McpToolsExecutionTest`. If reviewers request consolidation, consider exposing a curated v2 profile (e.g., 8–10 tools) via query param or separate endpoint.
2. **Migrate `session_token` auto-auth on `/oauth/authorize` to `HttpOnly; SameSite=Lax; Secure` cookie:** Eliminates token exposure in browser history/query strings during web-to-OAuth handoff.
3. **Distributed rate limiting (Redis):** `McpOAuthRateLimitFilter` is in-memory per container instance, appropriate for single-replica Railway deployment. Move to Redis/Bucket4j if scaling horizontally.
4. **Structured audit logging:** Record `userId`, `clientId`, `toolName`, `scope`, outcome, and latency (never arguments containing PII or tokens) for directory compliance audits.
5. **Custom domain for backend API (`api.mvdev.in`):** Optional — would unify branding across `mvdev.in`, OAuth consent, and `/mcp`. Do not switch until existing Railway URL clients migrate.
6. **PR #5 coordination:** Open PR #5 (`chore/mcp-registry-automation`) manages MCP Registry CI/CD workflows and does not conflict with backend/frontend files in this branch.

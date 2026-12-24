# PlacePrep — Anthropic Claude Connectors Directory Submission Package

> **Status:** Code & metadata **ready on branch `feat/mcp-directory-readiness`**. **NOT yet submitted or published in Claude.** Complete the deployment & manual publisher steps in Section 7 before submitting.

## 1. Official Requirements Referenced

- Anthropic Claude Connectors Directory Submission Portal: https://claude.ai/directory/manage
- Anthropic Remote MCP Connectors & Submission Guidelines: https://support.anthropic.com/en/articles/11175166-about-custom-integrations-using-remote-mcp
- Anthropic Building Custom Connectors / MCP Auth: https://docs.anthropic.com/en/docs/agents-and-tools/mcp

## 2. Connector Metadata

| Field | Value |
| --- | --- |
| **Connector Name** | `PlacePrep` |
| **One-Line Tagline (≤55 chars)** | `AI placement prep, tasks, roadmaps & progress via MCP` *(53 chars)* |
| **Category** | Education / Productivity |
| **Description** | Connect Claude directly to your PlacePrep placement preparation workspace. Check your readiness score, active Prep Architect roadmap, and daily reflection logs; search, create, update, reschedule, and complete study tasks; and manage notification preferences. All access is authenticated via OAuth 2.1 with PKCE S256 and strictly scoped to your own student account. |
| **Remote MCP Server URL** | `https://placeprep-production-cc7278c1.up.railway.app/mcp` |
| **Transport** | Streamable HTTP (stateless JSON-RPC 2.0 over `POST /mcp`, port 443) |
| **Website / Home URL** | `https://mvdev.in` |
| **Documentation URL** | `https://placeprep-production-cc7278c1.up.railway.app/docs/mcp/tools.md` |
| **Privacy Policy URL** | `https://placeprep-nine.vercel.app/privacy` |
| **Terms of Service URL** | `https://placeprep-nine.vercel.app/terms` |
| **Support URL** | `https://placeprep-nine.vercel.app/support` |
| **Support Email** | `support@mvdev.in` |
| **Icon / Logo** | `https://placeprep-production-cc7278c1.up.railway.app/logo.png` |

## 3. OAuth & Security Configuration

| Setting | Value |
| --- | --- |
| **Auth Flow** | OAuth 2.1 Authorization Code + PKCE (`S256`) |
| **Discovery (RFC 9728 PRM)** | `https://placeprep-production-cc7278c1.up.railway.app/.well-known/oauth-protected-resource/mcp` |
| **Discovery (RFC 8414 AS)** | `https://placeprep-production-cc7278c1.up.railway.app/.well-known/oauth-authorization-server` |
| **Dynamic Client Registration** | `POST /oauth/register` (RFC 7591, persisted HTTPS-only `redirect_uris`) |
| **Token Endpoint** | `POST /oauth/token` (`authorization_code`, rotating `refresh_token`) |
| **Revocation Endpoint** | `POST /oauth/revoke` (RFC 7009, form & JSON) |
| **Access Token TTL / Refresh TTL** | `1 hour` / `30 days` (single-use rotation + replay revocation) |
| **Default Scopes** | `openid profile email placeprep.profile.read placeprep.tasks.read placeprep.tasks.write placeprep.progress.read offline_access` |
| **Signing Algorithm / JWKS** | RS256 via `https://placeprep-production-cc7278c1.up.railway.app/oauth/jwks` |
| **User Data Isolation** | Enforced server-side from verified RS256 token `sub` + DB token record; internal web HS256 JWTs rejected |
| **Rate Limiting** | Sliding window per IP (`180/min` `/mcp`, `60/min` `/oauth/token`, `20/min` `/oauth/register`) |

## 4. Tool Summary & Safety Annotations

All **19 tools** include `title`, strict JSON Schema (`additionalProperties: false`), `maxLength`/`maxItems` constraints, and all 4 MCP annotations:
- **9 Read-Only tools (`readOnlyHint: true`):** `get_profile`, `get_progress_summary`, `get_tasks`, `get_task`, `search_tasks`, `get_prep_plan`, `list_prep_plans`, `get_daily_log`, `get_notification_preferences`.
- **1 Additive Write tool:** `create_task`.
- **6 Idempotent Update tools:** `update_task_status`, `update_task`, `bulk_complete_tasks`, `bulk_update_tasks`, `log_daily_reflection`, `update_notification_preferences`.
- **2 Destructive Delete tools (`destructiveHint: true`, max 50 IDs/call):** `delete_task`, `bulk_delete_tasks`.
- **1 Open-World Action tool (`openWorldHint: true`):** `send_test_notification` (sends only to the authenticated student's own configured channels).

All tool descriptions are concise, factual, and free of prompt-override or instruction-injection text.

## 5. Example Prompts (Required ≥3 for Directory Listing)

1. **Daily Check-In:** *"Check my pending PlacePrep tasks for today and summarize my current placement readiness score."*
2. **Adaptive Study Planning:** *"Review my active PlacePrep preparation plan and schedule three 45-minute DSA tasks for this week."*
3. **End-of-Day Progress Log:** *"Mark my completed tasks for today in PlacePrep and save my daily reflection: 2.5 hours studied, 120 focus minutes, wins: solved sliding window problems, mood 4, energy 4."*
4. **Notification Check:** *"Show my PlacePrep notification preferences and turn off daily email reminders."*

## 6. Reviewer Credentials & Test Cases

### Reviewer Account Procedure
- Use a dedicated non-privileged student account (no MFA/OTP blocker) seeded with synthetic roadmap, task, and reflection data.
- Supply credentials exclusively through Anthropic's secure submission form (never commit to Git).
- Revoke/rotate the reviewer account credentials after review completes.

### Functional Verification Checklist
- [ ] Unauthenticated `POST /mcp` and `GET /mcp` (`Accept: text/event-stream`) return `401` + `WWW-Authenticate: Bearer resource_metadata=...`
- [ ] OAuth DCR + PKCE `S256` consent screen renders cleanly with requested scopes and PlacePrep branding
- [ ] `initialize` echoes requested protocol version (`2025-11-25` / `2025-06-18` / `2025-03-26`)
- [ ] `tools/list` returns 19 tools with `title` and boolean annotations
- [ ] Read tools return only reviewer account data
- [ ] Write tools (`create_task`, `update_task_status`, `log_daily_reflection`) persist cleanly
- [ ] Destructive tools (`delete_task`, `bulk_delete_tasks`) request user approval and fail safely on foreign/missing UUIDs
- [ ] Token refresh rotates cleanly; revoked token returns `401 invalid_token`

## 7. Exact Manual Publisher Actions Required

1. **Merge & Deploy `feat/mcp-directory-readiness`** to production:
   - Railway backend (creates `oauth_clients` + `oauth_refresh_tokens` tables, exposes `/docs/mcp/tools.md`, fixes SSE `401` challenge & protocol negotiation, adds tool annotations).
   - Vercel frontend (serves public `/privacy`, `/terms`, and `/support` pages).
2. **Confirm persistent `OAUTH_PRIVATE_KEY_PEM`** is configured in Railway Variables.
3. **Re-run read-only production verification:** `node scripts/verify-mcp-production.mjs` (confirm all endpoint checks pass; `/.well-known/openai-apps-challenge` is only required for OpenAI).
4. **Log in to Claude** with a **Pro, Max, Ultra, Team, or Enterprise** account (Organization Owner or Directory permission for Team/Enterprise).
5. **Pre-test privately in Claude:** Settings → Connectors → Add custom connector → enter `https://placeprep-production-cc7278c1.up.railway.app/mcp`, authorize, and run the 4 example prompts above. Capture clean screenshots.
6. **Submit via https://claude.ai/directory/manage** using the metadata, URLs, docs, privacy disclosures, screenshots, and dedicated reviewer account from this package.

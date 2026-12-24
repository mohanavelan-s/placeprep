# PlacePrep — OpenAI ChatGPT App Directory Submission Package

> **Status:** Code & metadata **ready on branch `feat/mcp-directory-readiness`**. **NOT yet submitted or published in ChatGPT.** Complete the deployment & manual publisher steps in Section 7 before submitting.

## 1. Official Requirements Referenced

- OpenAI Apps SDK — Submit & App Review Guide: https://developers.openai.com/apps-sdk/deploy/submission
- OpenAI Apps SDK — Authentication (OAuth 2.1, PKCE, RFC 9728, DCR): https://developers.openai.com/apps-sdk/build/auth
- OpenAI Apps SDK — MCP Server & Tool Annotations: https://developers.openai.com/apps-sdk/build/mcp-server

## 2. Listing Metadata

| Field | Value |
| --- | --- |
| **App Name** | `PlacePrep` |
| **Short Tagline** | AI-powered placement preparation and student progress management. |
| **Category** | Education / Productivity |
| **Primary Description** | PlacePrep connects your placement preparation workspace directly to ChatGPT. View your target role, readiness score, weekly roadmap, and daily reflection logs; search, create, update, reschedule, and complete study tasks; and manage your notification preferences — all secured with OAuth 2.1 and strict per-student data isolation. |
| **Website URL** | `https://mvdev.in` (frontend app: `https://placeprep-nine.vercel.app`) |
| **Privacy Policy URL** | `https://placeprep-nine.vercel.app/privacy` |
| **Terms of Service URL** | `https://placeprep-nine.vercel.app/terms` |
| **Support URL** | `https://placeprep-nine.vercel.app/support` |
| **Support Contact** | `support@mvdev.in` |
| **Logo (PNG / SVG)** | `https://placeprep-production-cc7278c1.up.railway.app/logo.png` / `.../logo.svg` |
| **Documentation URL** | `https://placeprep-production-cc7278c1.up.railway.app/docs/mcp/tools.md` |

## 3. MCP & Authentication Configuration

| Setting | Value |
| --- | --- |
| **MCP Server URL** | `https://placeprep-production-cc7278c1.up.railway.app/mcp` |
| **Transport** | Streamable HTTP (stateless JSON-RPC 2.0 over `POST /mcp`) |
| **Supported Protocol Versions** | `2025-11-25`, `2025-06-18`, `2025-03-26`, `2024-11-05` |
| **Authentication Type** | OAuth 2.1 (Authorization Code + PKCE `S256`) |
| **Authorization Server Metadata** | `https://placeprep-production-cc7278c1.up.railway.app/.well-known/oauth-authorization-server` |
| **Protected Resource Metadata** | `https://placeprep-production-cc7278c1.up.railway.app/.well-known/oauth-protected-resource/mcp` |
| **Dynamic Client Registration** | `https://placeprep-production-cc7278c1.up.railway.app/oauth/register` (RFC 7591, persisted) |
| **Token Endpoint** | `https://placeprep-production-cc7278c1.up.railway.app/oauth/token` (`authorization_code`, `refresh_token`) |
| **Revocation Endpoint** | `https://placeprep-production-cc7278c1.up.railway.app/oauth/revoke` (RFC 7009) |
| **JWKS URI** | `https://placeprep-production-cc7278c1.up.railway.app/oauth/jwks` (RS256) |
| **Recommended Scopes** | `openid profile email placeprep.profile.read placeprep.tasks.read placeprep.tasks.write placeprep.progress.read offline_access` |
| **Domain Challenge Endpoint** | `https://placeprep-production-cc7278c1.up.railway.app/.well-known/openai-apps-challenge` *(activated when `OPENAI_APPS_CHALLENGE_TOKEN` env var is set in Railway)* |

## 4. Tool Annotations Matrix (All 19 Tools)

> **Reviewer note on tool count:** All 19 tools are retained for backward compatibility with existing PlacePrep MCP Registry clients (`in.mvdev/placeprep@1.0.0`). Every tool carries `title`, JSON Schema `inputSchema` with `additionalProperties: false`, and all four MCP annotations (`readOnlyHint`, `destructiveHint`, `idempotentHint`, `openWorldHint`). Destructive delete tools (`delete_task`, `bulk_delete_tasks`) are explicitly flagged `destructiveHint: true` and cap batch deletes at 50 UUIDs. Only `send_test_notification` is flagged `openWorldHint: true` (dispatches to the student's own configured email/push channels).

| Tool | Title | `readOnlyHint` | `destructiveHint` | `idempotentHint` | `openWorldHint` | Scope |
| --- | --- | :---: | :---: | :---: | :---: | --- |
| `get_profile` | Get Student Profile | `true` | `false` | `true` | `false` | `placeprep.profile.read` |
| `get_progress_summary` | Get Progress Summary | `true` | `false` | `true` | `false` | `placeprep.progress.read` |
| `get_tasks` | List Tasks | `true` | `false` | `true` | `false` | `placeprep.tasks.read` |
| `get_task` | Get Task | `true` | `false` | `true` | `false` | `placeprep.tasks.read` |
| `search_tasks` | Search Tasks | `true` | `false` | `true` | `false` | `placeprep.tasks.read` |
| `create_task` | Create Task | `false` | `false` | `false` | `false` | `placeprep.tasks.write` |
| `update_task_status` | Update Task Status | `false` | `false` | `true` | `false` | `placeprep.tasks.write` |
| `update_task` | Update Task | `false` | `false` | `true` | `false` | `placeprep.tasks.write` |
| `delete_task` | Delete Task | `false` | **`true`** | `true` | `false` | `placeprep.tasks.write` |
| `bulk_delete_tasks` | Bulk Delete Tasks | `false` | **`true`** | `true` | `false` | `placeprep.tasks.write` |
| `bulk_complete_tasks` | Bulk Complete Tasks | `false` | `false` | `true` | `false` | `placeprep.tasks.write` |
| `bulk_update_tasks` | Bulk Update Tasks | `false` | `false` | `true` | `false` | `placeprep.tasks.write` |
| `get_prep_plan` | Get Active Prep Plan | `true` | `false` | `true` | `false` | `placeprep.progress.read` |
| `list_prep_plans` | List Prep Plans | `true` | `false` | `true` | `false` | `placeprep.progress.read` |
| `get_daily_log` | Get Daily Reflection Log | `true` | `false` | `true` | `false` | `placeprep.progress.read` |
| `log_daily_reflection` | Log Daily Reflection | `false` | `false` | `true` | `false` | `placeprep.tasks.write` |
| `get_notification_preferences` | Get Notification Preferences | `true` | `false` | `true` | `false` | `placeprep.profile.read` |
| `update_notification_preferences` | Update Notification Preferences | `false` | `false` | `true` | `false` | `placeprep.tasks.write` |
| `send_test_notification` | Send Test Notification | `false` | `false` | `false` | **`true`** | `placeprep.tasks.write` |

## 5. Reviewer Instructions & Functional Test Cases

### Dedicated Reviewer Test Account Procedure
1. Create a dedicated, non-privileged PlacePrep student account (e.g. `openai-reviewer@<your-domain>`) using email + strong password (no MFA/OTP blocker).
2. Seed it with realistic **synthetic** data: 1 active Prep Architect roadmap, 5–6 sample tasks (DSA, Core, Aptitude), and 2 daily reflection logs.
3. Disable outbound marketing/email notifications on that account (or point to a disposable reviewer inbox).
4. Enter credentials **only** inside OpenAI's encrypted reviewer credentials field — never commit them to Git.

### Test Cases (Copy into Submission Notes)
1. **Read Profile & Progress (Positive):** Ask *"Show my PlacePrep profile and readiness summary."* → Calls `get_profile` / `get_progress_summary`; returns seeded role, streak, and readiness score.
2. **Task Create → Search → Complete → Delete (Positive Lifecycle):** Ask *"Create a 30-minute DSA task called 'Practice Binary Search on Answer' for today, find it, mark it completed, then delete it."* → Calls `create_task` → `search_tasks` → `update_task_status` → `delete_task` (with confirmation prompt for destructive delete).
3. **Roadmap Retrieval (Positive):** Ask *"Summarize my active PlacePrep roadmap."* → Calls `get_prep_plan`.
4. **Daily Reflection Upsert (Positive):** Ask *"Log today's reflection: 2 hours studied, 90 focus minutes, wins: finished graphs revision, mood 4, energy 4."* → Calls `log_daily_reflection`, verifiable via `get_daily_log`.
5. **Authorization / Negative Test:** Unauthenticated request or invalid token receives HTTP `401` with `WWW-Authenticate`; cross-user task UUID lookup returns an error without exposing data; read-only OAuth grant returns HTTP `403` on write tools.

## 6. Screenshots & Assets Checklist

- [ ] App icon PNG (`512×512` / high-res square, exported from `/logo.png` — verify crisp dark/light framing)
- [ ] OAuth consent screen capture showing PlacePrep branding, client identity, and granular scopes
- [ ] ChatGPT conversation showing `get_profile` / `get_tasks` formatted response
- [ ] ChatGPT conversation showing `create_task` + `bulk_complete_tasks` workflow
- [ ] ChatGPT confirmation prompt before `delete_task`
- [ ] Live screenshot of `https://placeprep-nine.vercel.app/privacy` and `/support`

## 7. Exact Manual Publisher Actions Required

1. **Merge & Deploy this branch (`feat/mcp-directory-readiness`)** after review:
   - Deploy **Railway backend** (auto-creates `oauth_clients` and `oauth_refresh_tokens` tables via `PlacePrepSchemaMigration`, serves `/docs/mcp/tools.md`, adds tool annotations, fixes `Accept: text/event-stream` `WWW-Authenticate` challenge).
   - Deploy **Vercel frontend** (publishes real public `/privacy`, `/terms`, and `/support` pages).
2. **Verify `OAUTH_PRIVATE_KEY_PEM` in Railway:** Confirm a persistent RSA-2048 PKCS#8 private key is set in Railway Variables (never print or commit it) so restarts do not invalidate issued access tokens.
3. **Complete OpenAI Platform Organization Verification:** Go to https://platform.openai.com/settings/organization/general and complete identity verification (individual or business).
4. **Configure OpenAI Domain Verification Challenge:**
   - Start submission in OpenAI Platform Dashboard (Apps / Connectors) with MCP URL `https://placeprep-production-cc7278c1.up.railway.app/mcp`.
   - Copy the exact challenge token shown by OpenAI.
   - Set `OPENAI_APPS_CHALLENGE_TOKEN=<token>` in **Railway → Backend Service → Variables** (triggers redeploy).
   - Verify `https://placeprep-production-cc7278c1.up.railway.app/.well-known/openai-apps-challenge` returns `HTTP 200 text/plain` with the exact token.
5. **Re-run the read-only production probe:**
   ```bash
   node scripts/verify-mcp-production.mjs
   ```
   Confirm **12/12 PASS** (including `GET /mcp` SSE `401 + WWW-Authenticate`, `/docs/mcp/tools.md` `200`, `grants=[authorization_code,refresh_token]`, and `/.well-known/openai-apps-challenge` `200`).
6. **Upload reviewer credentials, screenshots, and submit for OpenAI App Review.**

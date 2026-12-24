# PlacePrep MCP Server — Tool & Integration Reference

**Endpoint:** `https://placeprep-production-cc7278c1.up.railway.app/mcp`  
**Transport:** MCP Streamable HTTP (`POST /mcp`, stateless JSON-RPC 2.0)  
**Authentication:** OAuth 2.1 Authorization Code + PKCE (`S256`) with Refresh Token rotation  
**Protected Resource Metadata:** `/.well-known/oauth-protected-resource/mcp`  
**Authorization Server Metadata:** `/.well-known/oauth-authorization-server`  
**Dynamic Client Registration:** `POST /oauth/register` (RFC 7591)  
**Token Revocation:** `POST /oauth/revoke` (RFC 7009)

## Privacy, Terms & Support

- **Privacy Policy:** https://placeprep-nine.vercel.app/privacy
- **Terms of Service:** https://placeprep-nine.vercel.app/terms
- **Support:** https://placeprep-nine.vercel.app/support

## Supported OAuth Scopes

| Scope | Access | Purpose |
| --- | --- | --- |
| `openid`, `profile`, `email` | Read | Identify your PlacePrep account |
| `placeprep.profile.read` | Read | View profile, target role, streak, and notification preferences |
| `placeprep.tasks.read` | Read | View and search preparation tasks |
| `placeprep.tasks.write` | Write | Create, update, complete, delete tasks, log reflections, and update/test notifications |
| `placeprep.progress.read` | Read | View readiness analytics, preparation plans, and daily reflection logs |
| `offline_access` | Refresh | Keep the connector signed in across sessions via rotating refresh tokens |
| `placeprep.all` / `placeprep:all` | Read + Write | Full workspace access across all PlacePrep MCP tools |

## Tool Catalog (19 Tools)

| Tool | Title | Required Scope | Read-Only | Destructive | Idempotent | Open World | Summary |
| --- | --- | --- | :---: | :---: | :---: | :---: | --- |
| `get_profile` | Get Student Profile | `placeprep.profile.read` | Yes | No | Yes | No | Profile, target role, deadline, streak, readiness, and topic strengths. |
| `get_progress_summary` | Get Progress Summary | `placeprep.progress.read` | Yes | No | Yes | No | Readiness analytics, weekly completion velocity, and topic strengths. |
| `get_tasks` | List Tasks | `placeprep.tasks.read` | Yes | No | Yes | No | List tasks with optional date, status, category, and limit filters. |
| `get_task` | Get Task | `placeprep.tasks.read` | Yes | No | Yes | No | Retrieve one student-owned task by UUID. |
| `search_tasks` | Search Tasks | `placeprep.tasks.read` | Yes | No | Yes | No | Search tasks by keyword across title, description, and subcategory. |
| `create_task` | Create Task | `placeprep.tasks.write` | No | No | No | No | Create a new scheduled preparation task. |
| `update_task_status` | Update Task Status | `placeprep.tasks.write` | No | No | Yes | No | Update status and optional actual minutes for a task. |
| `update_task` | Update Task | `placeprep.tasks.write` | No | No | Yes | No | Update task fields including title, priority, date, duration, and status. |
| `delete_task` | Delete Task | `placeprep.tasks.write` | No | **Yes** | Yes | No | Permanently delete one student-owned task by UUID. |
| `bulk_delete_tasks` | Bulk Delete Tasks | `placeprep.tasks.write` | No | **Yes** | Yes | No | Permanently delete up to 50 student-owned tasks by UUID (idempotent on missing IDs). |
| `bulk_complete_tasks` | Bulk Complete Tasks | `placeprep.tasks.write` | No | No | Yes | No | Mark up to 50 student-owned tasks completed. |
| `bulk_update_tasks` | Bulk Update Tasks | `placeprep.tasks.write` | No | No | Yes | No | Reschedule or update up to 50 student-owned tasks. |
| `get_prep_plan` | Get Active Prep Plan | `placeprep.progress.read` | Yes | No | Yes | No | Retrieve the active Prep Architect roadmap and weekly milestones. |
| `list_prep_plans` | List Prep Plans | `placeprep.progress.read` | Yes | No | Yes | No | List current and previous preparation plan versions. |
| `get_daily_log` | Get Daily Reflection | `placeprep.progress.read` | Yes | No | Yes | No | Retrieve hours studied, focus minutes, mood, energy, wins, and blockers. |
| `log_daily_reflection` | Log Daily Reflection | `placeprep.tasks.write` | No | No | Yes | No | Create or update a daily reflection log entry. |
| `get_notification_preferences` | Get Notification Preferences | `placeprep.profile.read` | Yes | No | Yes | No | Read master, email, and push notification settings. |
| `update_notification_preferences` | Update Notification Preferences | `placeprep.tasks.write` | No | No | Yes | No | Update master, email, and browser notification toggles. |
| `send_test_notification` | Send Test Notification | `placeprep.tasks.write` | No | No | No | **Yes** | Send a test notification through the student's configured channels. |

## Example Prompts

1. **Daily Check-In:** *"What are my pending DSA tasks for today in PlacePrep, and how is my current readiness score looking?"*
2. **Plan & Schedule:** *"Check my active PlacePrep preparation plan and create three 45-minute tasks for this week covering my weakest topic."*
3. **End-of-Day Wrap-Up:** *"Mark today's completed tasks in PlacePrep, and log my daily reflection: 2.5 hours studied, 120 focus minutes, wins: solved sliding window patterns, mood 4, energy 4."*
4. **Notification Audit:** *"Show my PlacePrep notification preferences and turn off daily email reminders."*

## Security & Data Isolation

- Every MCP tool call resolves the authenticated student strictly from the verified RS256 OAuth access token and active database token record.
- Cross-user access is denied at the service/repository layer; bulk operations report unauthorized task IDs without modifying or disclosing other students' data.
- Tokens expire after 1 hour (`access_token`); refresh tokens rotate on every use and can be revoked anytime via `POST /oauth/revoke`.
- PlacePrep internal web HS256 JWTs are explicitly rejected on `/mcp`.

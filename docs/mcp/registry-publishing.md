# PlacePrep Official MCP Registry Publishing Guide

This document defines the secure, browser-managed workflow for validating and publishing **PlacePrep** (`in.mvdev/placeprep`) to the official Model Context Protocol Registry (`https://registry.modelcontextprotocol.io`).

---

## 1. Namespace & Official Authentication Methods

Because PlacePrep publishes under the custom domain namespace **`in.mvdev/placeprep`**, **GitHub OIDC (`github-oidc`) cannot be used** (GitHub OIDC only authorizes `io.github.<user-or-org>/*`).

Per the official `modelcontextprotocol/registry` source (`v1.8.41`, `internal/api/handlers/v0/auth/http.go` and `cmd/publisher/commands/login.go`), two domain-based verification methods are officially supported:

| Method | Proof Location | Registry Requirements |
| --- | --- | --- |
| **HTTP (Recommended here)** | `https://mvdev.in/.well-known/mcp-registry-auth` | HTTPS `200 OK`, **no redirects** (`http.ErrUseLastResponse`), `<= 4096` bytes, trimmed plain text: `v=MCPv1; k=ed25519; p=<BASE64_PUBLIC_KEY>`. Fetched with `User-Agent: mcp-registry/1.0` and `Accept: text/plain` (10s per-attempt timeout, max 2 attempts). |
| **DNS (Alternative)** | Apex TXT record on `mvdev.in` (not a `_mcp-auth` subdomain) | `mvdev.in. IN TXT "v=MCPv1; k=ed25519; p=<BASE64_PUBLIC_KEY>"`. |

> **Important finding for `mvdev.in`:** As of `2026-12-21`, `https://mvdev.in/.well-known/mcp-registry-auth` is served by **Vercel** (Mohanavelan's personal portfolio SPA) and currently returns `index.html` (`4503` bytes, exceeding the `4096`-byte limit and failing the `v=MCPv1` format). It is **not** served by this repository (`placeprep-nine.vercel.app`) or the Railway Spring Boot backend (`placeprep-production-cc7278c1.up.railway.app`).

Because the `mvdev.in` site is hosted separately from PlacePrep, you must add the HTTP verification file to the **`mvdev.in` Vercel site** (or add an apex TXT record in DNS if you prefer not to touch the portfolio repo). Do **not** alter any existing DNS records (`resend-domain-verification`, `google-site-verification`, `A`, or `AAAA`).

---

## 2. Browser-Managed Key Generation & Persistence (Zero Local PowerShell)

Your signing key must remain **persistent** across deployments and workflow runs so future versions of `in.mvdev/placeprep` continue to verify cleanly.

### Option A — Ed25519 Keypair via GitHub Codespaces (Browser-Only)

1. Open any private repository or Codespace in your browser (or launch a temporary Codespace on `mohanavelan-s/placeprep` and delete it when done).
2. In the browser terminal (Linux / OpenSSL 3.0 preinstalled), run:

```bash
# Generate a persistent Ed25519 keypair
openssl genpkey -algorithm Ed25519 -out /tmp/mcp-key.pem

# 1. PUBLIC value (safe to host at https://mvdev.in/.well-known/mcp-registry-auth)
PUB="$(openssl pkey -in /tmp/mcp-key.pem -pubout -outform DER | tail -c 32 | base64 -w0)"
echo "v=MCPv1; k=ed25519; p=${PUB}"

# 2. PRIVATE hex seed (64 hex chars — copy ONLY into GitHub Environment secret & password manager)
openssl pkey -in /tmp/mcp-key.pem -noout -text | sed -n '/priv:/,/pub:/p' | sed '1d;$d' | tr -d ' :\n'; echo

# 3. Clean up temporary file immediately after copying both values
shred -u /tmp/mcp-key.pem 2>/dev/null || rm -f /tmp/mcp-key.pem
```

3. Store the **64-character hex private key** in two places only:
   - GitHub Environment secret **`MCP_PRIVATE_KEY`** inside the protected `mcp-registry-publish` environment (see Section 4).
   - Your encrypted password manager (1Password / Bitwarden / KeePassXC) as a durable backup for recovery or future migration.
4. **Never** commit the private key, PEM file, or hex seed to Git, issues, PRs, or logs.

### Option B — Keyless Cloud KMS Upgrade (Optional Enterprise Path)

`mcp-publisher v1.8.41` also supports out-of-process signing so the private key never leaves a cloud HSM:
- **Google Cloud KMS:** `mcp-publisher login http google-kms --domain mvdev.in --resource projects/.../cryptoKeyVersions/1`
- **Azure Key Vault:** `mcp-publisher login http azure-key-vault --domain mvdev.in --vault <vault> --key <key>`

---

## 3. Host HTTP Domain Verification on `mvdev.in`

In the **`mvdev.in` Vercel website repository**:

1. Create `public/.well-known/mcp-registry-auth` containing **exactly one line** (no HTML, no trailing spaces, see `docs/mcp/examples/mcp-registry-auth.example`):

```text
v=MCPv1; k=ed25519; p=<YOUR_BASE64_ED25519_PUBLIC_KEY>
```

2. Ensure your `mvdev.in` `vercel.json` serves `/.well-known/mcp-registry-auth` as plain text and does **not** rewrite it to `/index.html` or redirect `mvdev.in` → `www.mvdev.in`:

```json
{
  "headers": [
    {
      "source": "/.well-known/mcp-registry-auth",
      "headers": [
        { "key": "Content-Type", "value": "text/plain; charset=utf-8" },
        { "key": "Cache-Control", "value": "public, max-age=300" }
      ]
    }
  ],
  "rewrites": [
    {
      "source": "/((?!\\.well-known/).*)",
      "destination": "/index.html"
    }
  ]
}
```

3. Deploy the `mvdev.in` site in Vercel, then confirm `https://mvdev.in/.well-known/mcp-registry-auth` opens directly in your browser (without redirecting to `www.`) and displays only the `v=MCPv1; k=ed25519; p=...` line.

### Alternative: DNS TXT Verification (if you prefer not to edit `mvdev.in`)

If you ever choose `auth_method: dns` in the workflow, add **one new** apex TXT record (`@` / `mvdev.in`) in your DNS dashboard (leaving existing TXT/A/AAAA records untouched):

```text
Type: TXT
Name: @
Content: v=MCPv1; k=ed25519; p=<YOUR_BASE64_ED25519_PUBLIC_KEY>
TTL: Auto
```

---

## 4. Configure Protected GitHub Environment & Approval Gate

In **GitHub → `mohanavelan-s/placeprep` → Settings → Environments**:

1. Click **New environment** and name it exactly: **`mcp-registry-publish`**
2. Enable **Required reviewers** and add yourself (`mohanavelan-s`). Every registry publish will pause until you click **Review deployments → Approve and deploy**.
3. Under **Deployment branches and tags**, select **Selected branches and tags** → add rule **`main`** only.
4. Under **Environment secrets** (NOT repository secrets!), click **Add environment secret**:
   - Name: **`MCP_PRIVATE_KEY`**
   - Value: the 64-character hex Ed25519 private key from Section 2.

*(Least privilege note: both workflows declare `permissions: {}` at top level and `contents: read` at job level. Domain auth does not require `id-token: write`, `contents: write`, or any PAT.)*

---

## 5. Run Validation & Publication from GitHub Browser UI

1. **Automated Validation (`.github/workflows/mcp-registry-validate.yml`):**
   - Runs automatically on PRs and pushes to `main` touching `server.json`, MCP workflows, or these docs.
   - Verifies `mcp-publisher` `v1.8.41` with Cosign Sigstore bundle verification.
   - Validates `server.json` invariants + official schema + live MCP endpoint checks + reports `mvdev.in` proof readiness.
2. **Dry Run (`.github/workflows/mcp-registry-publish.yml`):**
   - Go to **Actions → Publish to Official MCP Registry → Run workflow**.
   - Keep `dry_run: true`, confirm `expected_version: 1.0.0`, `auth_method: http`.
   - Approve the `mcp-registry-publish` environment prompt.
   - Verify it reports **Verified Ed25519 keypair match** and **MCP Registry Dry Run Passed** (nothing published yet).
3. **Real Publication:**
   - Re-run **Publish to Official MCP Registry** with **`dry_run: false`**.
   - Approve the `mcp-registry-publish` environment prompt.
   - The workflow signs in via `MCP_PRIVATE_KEY` environment variable (never on the command line), publishes `in.mvdev/placeprep`, verifies the published API URL, and deletes the temporary token and binary in `if: always()`.
   - If a network hiccup happens after the registry accepted a write, rerun with **`skip_existing: true`**.

---

## 6. Key Rotation Procedure

To rotate the Ed25519 key without breaking ownership verification:
1. Generate a new Ed25519 keypair.
2. Update `https://mvdev.in/.well-known/mcp-registry-auth` (or add a second TXT record for DNS) with the new public key **first**, and confirm it serves live.
3. Update `MCP_PRIVATE_KEY` in the `mcp-registry-publish` GitHub Environment secret.
4. Run a `dry_run: true` publish workflow to prove the new key matches the live proof record.
5. Delete the old private key from your password manager.

---

## 7. Streamable HTTP & OAuth Compatibility Findings (`2026-12-21` Live Probe)

All live checks were executed read-only against `https://placeprep-production-cc7278c1.up.railway.app`:

| Check | Live Result | Spec Status |
| --- | --- | --- |
| `POST /mcp` (unauthenticated) | `HTTP 401`, `WWW-Authenticate: Bearer resource_metadata=".../.well-known/oauth-protected-resource/mcp"`, JSON-RPC `-32001` | **PASS** |
| `DELETE /mcp` (unauthenticated) | `HTTP 401`, `WWW-Authenticate: Bearer resource_metadata="..."` | **PASS** |
| `POST /mcp` (`Origin: https://evil.example.com`) | `HTTP 403 Invalid CORS request` | **PASS** |
| `OPTIONS /mcp` (allowed Origin `https://placeprep-nine.vercel.app`) | `HTTP 200`, allows `authorization, content-type, mcp-protocol-version` | **PASS** |
| `POST /mcp` (invalid Bearer + `MCP-Protocol-Version: 2025-11-25`) | `HTTP 401`, `WWW-Authenticate: Bearer error="invalid_token" ...` | **PASS** |
| `/.well-known/oauth-protected-resource/mcp` & root alias | `HTTP 200`, RFC 9728 metadata, `resource` matches `/mcp` | **PASS** |
| `/.well-known/oauth-authorization-server` & `/openid-configuration` | `HTTP 200`, PKCE `S256`, DCR `/oauth/register`, revocation `/oauth/revoke` | **PASS** |
| `/oauth/jwks` | `HTTP 200`, active RS256 key (`placeprep-oauth-key-1`) | **PASS** |
| `/logo.png` & `/logo.svg` | `HTTP 200` (`image/png`, `image/svg+xml`) | **PASS** |
| `GET /mcp` (`Accept: text/event-stream`) | `HTTP 401` JSON `{"success":false,...}` **without** `WWW-Authenticate` | **DEFECT (follow-up backend PR)** |
| `POST /mcp` (`Accept: text/event-stream` only) | `HTTP 401` JSON `{"success":false,...}` **without** `WWW-Authenticate` | **DEFECT (follow-up backend PR)** |
| `McpController` `initialize` `protocolVersion` | Hardcodes `"2024-11-05"` instead of negotiating `2025-11-25` / `2025-06-18` / `2025-03-26` | **DEFECT (follow-up backend PR)** |
| `MCP-Protocol-Version` header validation | Not enforced in `McpController` | **DEFECT (follow-up backend PR)** |
| `GET /mcp` SSE stream support | Returns `200 OK` JSON status on auth instead of `405 Method Not Allowed` (when no SSE stream is offered) | **GAP (follow-up backend PR)** |
| `resource_documentation` (`/docs/mcp/tools.md`) | Returns `HTTP 401 Unauthorized` | **DEFECT (follow-up backend PR)** |
| `SecurityConfig` CORS `https://*.vercel.app` | Allows any third-party `*.vercel.app` origin with `allowCredentials(true)` | **SECURITY ADVISORY (follow-up backend PR)** |

Per scope constraints, **the running Spring Boot backend was not modified in this PR**; address those items in a dedicated backend compatibility PR before enabling strict Streamable HTTP-only clients.

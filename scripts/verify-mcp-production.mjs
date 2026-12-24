#!/usr/bin/env node
/**
 * Safe, read-only production availability probe for PlacePrep MCP & OAuth endpoints.
 * Never mutates user data, never calls destructive tools, never sends credentials.
 *
 * Usage:
 *   node scripts/verify-mcp-production.mjs
 *   node scripts/verify-mcp-production.mjs https://placeprep-production-cc7278c1.up.railway.app https://placeprep-nine.vercel.app
 */

const apiBase = (process.argv[2] || "https://placeprep-production-cc7278c1.up.railway.app").replace(/\/$/, "");
const webBase = (process.argv[3] || "https://placeprep-nine.vercel.app").replace(/\/$/, "");

const checks = [];

async function check(name, fn) {
  const started = Date.now();
  try {
    const detail = await fn();
    const ms = Date.now() - started;
    checks.push({ name, status: "PASS", ms, detail });
    console.log(`[PASS] ${name} (${ms}ms) — ${detail}`);
  } catch (err) {
    const ms = Date.now() - started;
    checks.push({ name, status: "FAIL", ms, detail: err.message });
    console.log(`[FAIL] ${name} (${ms}ms) — ${err.message}`);
  }
}

await check("Health endpoint", async () => {
  const res = await fetch(`${apiBase}/api/health`);
  if (res.status !== 200) throw new Error(`Expected 200, got ${res.status}`);
  return `HTTP ${res.status}`;
});

await check("Protected Resource Metadata (RFC 9728)", async () => {
  const res = await fetch(`${apiBase}/.well-known/oauth-protected-resource/mcp`);
  if (res.status !== 200) throw new Error(`Expected 200, got ${res.status}`);
  const data = await res.json();
  if (!data.resource || !Array.isArray(data.authorization_servers)) {
    throw new Error("Missing resource or authorization_servers");
  }
  return `resource=${data.resource}, docs=${data.resource_documentation || "unset"}`;
});

await check("Authorization Server Metadata (RFC 8414)", async () => {
  const res = await fetch(`${apiBase}/.well-known/oauth-authorization-server`);
  if (res.status !== 200) throw new Error(`Expected 200, got ${res.status}`);
  const data = await res.json();
  const grants = (data.grant_types_supported || []).join(",");
  return `grants=[${grants}], pkce=${(data.code_challenge_methods_supported || []).join(",")}, docs=${data.service_documentation || "unset"}`;
});

await check("JWKS endpoint", async () => {
  const res = await fetch(`${apiBase}/oauth/jwks`);
  if (res.status !== 200) throw new Error(`Expected 200, got ${res.status}`);
  const data = await res.json();
  if (!Array.isArray(data.keys) || data.keys.length === 0) throw new Error("Empty JWKS");
  return `keys=${data.keys.length}, kid=${data.keys[0].kid}, alg=${data.keys[0].alg}`;
});

await check("POST /mcp unauthenticated challenge", async () => {
  const res = await fetch(`${apiBase}/mcp`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "initialize" }),
  });
  const wwwAuth = res.headers.get("www-authenticate") || "";
  if (res.status !== 401 || !wwwAuth.includes("resource_metadata=")) {
    throw new Error(`status=${res.status}, www-authenticate=${wwwAuth || "(missing)"}`);
  }
  return `HTTP 401 + WWW-Authenticate`;
});

await check("GET /mcp (SSE Accept) unauthenticated challenge", async () => {
  const res = await fetch(`${apiBase}/mcp`, {
    method: "GET",
    headers: { Accept: "text/event-stream" },
  });
  const wwwAuth = res.headers.get("www-authenticate") || "";
  if (res.status !== 401 || !wwwAuth.includes("resource_metadata=")) {
    throw new Error(`status=${res.status}, www-authenticate=${wwwAuth || "(missing)"}`);
  }
  return `HTTP 401 + WWW-Authenticate`;
});

await check("POST /mcp invalid bearer token", async () => {
  const res = await fetch(`${apiBase}/mcp`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: "Bearer invalid.token.probe",
      "MCP-Protocol-Version": "2025-11-25",
    },
    body: JSON.stringify({ jsonrpc: "2.0", id: 2, method: "ping" }),
  });
  const wwwAuth = res.headers.get("www-authenticate") || "";
  if (res.status !== 401 || !wwwAuth.includes('error="invalid_token"')) {
    throw new Error(`status=${res.status}, www-authenticate=${wwwAuth || "(missing)"}`);
  }
  return `HTTP 401 + invalid_token`;
});

await check("CORS rejects untrusted origin", async () => {
  const res = await fetch(`${apiBase}/mcp`, {
    method: "POST",
    headers: { Origin: "https://evil.example.com", "Content-Type": "application/json" },
    body: JSON.stringify({ jsonrpc: "2.0", id: 3, method: "ping" }),
  });
  if (res.status !== 403) throw new Error(`Expected 403, got ${res.status}`);
  return `HTTP 403`;
});

await check("Public MCP tools documentation", async () => {
  const res = await fetch(`${apiBase}/docs/mcp/tools.md`);
  if (res.status !== 200) throw new Error(`Expected 200, got ${res.status}`);
  return `HTTP 200 (${res.headers.get("content-type") || "unknown"})`;
});

await check("OpenAI apps challenge endpoint", async () => {
  const res = await fetch(`${apiBase}/.well-known/openai-apps-challenge`);
  return `HTTP ${res.status} (${res.status === 200 ? "token configured" : "awaiting OPENAI_APPS_CHALLENGE_TOKEN env var"})`;
});

await check("MCP Registry auth file on mvdev.in", async () => {
  const res = await fetch("https://mvdev.in/.well-known/mcp-registry-auth");
  if (res.status !== 200) throw new Error(`Expected 200, got ${res.status}`);
  const len = (await res.text()).length;
  return `HTTP 200 (${len} bytes)`;
});

await check("Frontend legal URLs reachability", async () => {
  const results = [];
  for (const path of ["/privacy", "/terms", "/support"]) {
    const res = await fetch(`${webBase}${path}`);
    results.push(`${path}=${res.status}`);
  }
  return results.join(", ");
});

const failed = checks.filter((c) => c.status === "FAIL");
console.log(`\nSummary: ${checks.length - failed.length}/${checks.length} checks passed.`);
if (failed.length > 0) {
  process.exitCode = 1;
}

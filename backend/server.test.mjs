import test, { before, after } from "node:test";
import assert from "node:assert/strict";
import { spawn } from "node:child_process";

const port = 18765;
const baseUrl = `http://127.0.0.1:${port}`;
let server;

before(async () => {
  server = spawn(process.execPath, ["server.mjs"], {
    cwd: new URL(".", import.meta.url),
    env: { ...process.env, PORT: String(port), NEXUS_ACCESS_TOKEN: "test-nexus-token" },
    stdio: "ignore"
  });

  let ready = false;
  for (let attempt = 0; attempt < 50; attempt++) {
    if (server.exitCode !== null) throw new Error("Backend exited before starting.");
    try {
      const response = await fetch(baseUrl + "/health");
      if (response.ok) { ready = true; break; }
    } catch { }
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  if (!ready) throw new Error("Backend did not become ready.");
});

after(() => {
  if (server && server.exitCode === null) server.kill("SIGTERM");
});

test("health endpoint reports service readiness", async () => {
  const response = await fetch(baseUrl + "/health");
  assert.equal(response.status, 200);
  const body = await response.json();
  assert.equal(body.ok, true);
  assert.equal(body.service, "Project Nexus backend");
});

test("unknown routes return 404", async () => {
  const response = await fetch(baseUrl + "/missing");
  assert.equal(response.status, 404);
});

test("generation rejects an invalid app token", async () => {
  const response = await fetch(baseUrl + "/api/generate", {
    method: "POST",
    headers: { "Content-Type": "application/json", "X-Nexus-Token": "wrong-token" },
    body: JSON.stringify({ prompt: "hello" })
  });
  assert.equal(response.status, 401);
});

test("generation reports missing server-side API key only after app authentication", async () => {
  const response = await fetch(baseUrl + "/api/generate", {
    method: "POST",
    headers: { "Content-Type": "application/json", "X-Nexus-Token": "test-nexus-token" },
    body: JSON.stringify({ prompt: "hello" })
  });
  assert.equal(response.status, 503);
  const body = await response.json();
  assert.match(body.error, /AI service key/);
});

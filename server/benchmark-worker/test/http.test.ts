import { env } from "cloudflare:test";
import { beforeEach, describe, expect, it } from "vitest";
import { DAILY_CRON, etagMatches, handleRequest, handleScheduled, MAX_DAILY_BYTES, upsertDaily, PUBLISH_CRON, type Env, type Limiter } from "../src/index";
import { NOW, pid, row, summary } from "./fixtures";

const BASE = "https://benchmark.test";

function post(path: string, body: unknown, headers: Record<string, string> = {}) {
  return new Request(BASE + path, {
    method: "POST",
    headers: { "Content-Type": "application/json; charset=utf-8", ...headers },
    body: typeof body === "string" ? body : JSON.stringify(body),
  });
}

const call = (req: Request, e: Env = env) => handleRequest(req, e, NOW);
const count = async () => (await env.DB.prepare("SELECT COUNT(*) AS n FROM daily").first<{ n: number }>())!.n;

beforeEach(async () => {
  await env.DB.batch([env.DB.prepare("DELETE FROM daily"), env.DB.prepare("DELETE FROM snapshot")]);
});

describe("POST /v1/daily", () => {
  it("stores one row per pid and date and overwrites on resend", async () => {
    expect((await call(post("/v1/daily", summary()))).status).toBe(200);
    expect((await call(post("/v1/daily", summary({ unlocks: 10 })))).status).toBe(200);
    expect((await call(post("/v1/daily", summary({ date: "2026-12-05" })))).status).toBe(200);
    expect(await count()).toBe(2);
    const r = await env.DB.prepare("SELECT unlocks FROM daily WHERE date = '2026-12-06'").first<{ unlocks: number }>();
    expect(r?.unlocks).toBe(10);
  });

  it("stores app use when sent and leaves it empty for older apps", async () => {
    expect((await call(post("/v1/daily", summary({ appUse: { opens: 3, min: 4, widget: true, widgetTaps: 1 } })))).status).toBe(200);
    expect((await call(post("/v1/daily", summary({ date: "2026-12-05" })))).status).toBe(200);
    const rows = await env.DB.prepare("SELECT date, app_opens, app_min, widget, widget_taps FROM daily ORDER BY date").all();
    expect(rows.results).toEqual([
      { date: "2026-12-05", app_opens: null, app_min: null, widget: null, widget_taps: null },
      { date: "2026-12-06", app_opens: 3, app_min: 4, widget: 1, widget_taps: 1 },
    ]);
  });

  it("rejects invalid summaries without storing them", async () => {
    const res = await call(post("/v1/daily", summary({ schema: 2 })));
    expect(res.status).toBe(400);
    expect(await res.json()).toEqual({ error: "invalid:schema" });
    expect((await call(post("/v1/daily", "{not json"))).status).toBe(400);
    expect(await count()).toBe(0);
  });

  it("limits body size, content type and method", async () => {
    const big = JSON.stringify({ ...summary(), pad: "x".repeat(MAX_DAILY_BYTES) });
    expect((await call(post("/v1/daily", big))).status).toBe(413);
    expect((await call(post("/v1/daily", summary(), { "Content-Type": "text/plain" }))).status).toBe(415);
    expect((await call(new Request(BASE + "/v1/daily"))).status).toBe(405);
    expect((await call(new Request(BASE + "/"))).status).toBe(404);
    expect(await count()).toBe(0);
  });

  it("returns 429 when the participant is rate limited", async () => {
    const seen: string[] = [];
    const deny: Limiter = { limit: async ({ key }) => (seen.push(key), { success: false }) };
    const res = await call(post("/v1/daily", summary()), { DB: env.DB, PID_LIMITER: deny });
    expect(res.status).toBe(429);
    expect(seen).toEqual([`daily:${pid(1)}`]);
    expect(await count()).toBe(0);
  });

  it("returns 429 when the route is saturated, before reading the body", async () => {
    const deny: Limiter = { limit: async () => ({ success: false }) };
    expect((await call(post("/v1/daily", summary()), { DB: env.DB, GLOBAL_LIMITER: deny })).status).toBe(429);
  });

  it("never stores IP addresses or receive times", async () => {
    await call(post("/v1/daily", summary(), { "CF-Connecting-IP": "203.0.113.7", "X-Forwarded-For": "203.0.113.7" }));
    const cols = await env.DB.prepare("SELECT name FROM pragma_table_info('daily')").all<{ name: string }>();
    const names = cols.results.map((c) => c.name);
    expect(names.some((n) => /ip|addr|received|created|updated|ua|agent/i.test(n))).toBe(false);
    const stored = JSON.stringify(await env.DB.prepare("SELECT * FROM daily").all());
    expect(stored).not.toContain("203.0.113.7");
  });
});

describe("POST /v1/delete", () => {
  it("deletes every row of the given IDs only", async () => {
    for (const p of [1, 2, 3]) for (const d of ["2026-12-05", "2026-12-06"]) await upsertDaily(env.DB, row({ pid: pid(p), date: d }));
    const res = await call(post("/v1/delete", { pids: [pid(1), pid(2).toUpperCase(), pid(99)] }));
    expect(res.status).toBe(200);
    const left = await env.DB.prepare("SELECT DISTINCT pid FROM daily").all<{ pid: string }>();
    expect(left.results.map((r) => r.pid)).toEqual([pid(3)]);
  });

  it("is idempotent and validates input", async () => {
    expect((await call(post("/v1/delete", { pids: [pid(5)] }))).status).toBe(200);
    expect((await call(post("/v1/delete", { pids: ["x"] }))).status).toBe(400);
    expect((await call(post("/v1/delete", { pids: [] }))).status).toBe(400);
  });
});

describe("GET /v1/benchmark_v1.json", () => {
  const get = (headers: Record<string, string> = {}) => call(new Request(BASE + "/v1/benchmark_v1.json", { headers }));

  it("is 404 until the first publish run", async () => {
    expect((await get()).status).toBe(404);
  });

  it("serves the published table with ETag and 304", async () => {
    for (let p = 1; p <= 5; p++) await upsertDaily(env.DB, row({ pid: pid(p), date: "2026-12-04" }));
    await handleScheduled(PUBLISH_CRON, env, NOW);
    const res = await get();
    expect(res.status).toBe(200);
    const etag = res.headers.get("ETag")!;
    expect(etag).toMatch(/^"[0-9a-f]{32}"$/);
    const body = await res.json<{ modelVersion: number; cells: { participants: number }[] }>();
    expect(body.modelVersion).toBe(6);
    expect(body.cells.every((c) => c.participants >= 5)).toBe(true);

    const again = await get({ "If-None-Match": etag });
    expect(again.status).toBe(304);
    expect(again.headers.get("ETag")).toBe(etag);
    expect(await again.text()).toBe("");
    expect((await get({ "If-None-Match": '"other"' })).status).toBe(200);
  });

  it("matches weak and listed ETags", () => {
    expect(etagMatches('W/"a", "b"', '"a"')).toBe(true);
    expect(etagMatches("*", '"a"')).toBe(true);
    expect(etagMatches('"b"', '"a"')).toBe(false);
    expect(etagMatches(null, '"a"')).toBe(false);
  });
});

describe("scheduled", () => {
  it("daily cron prunes, publish cron publishes", async () => {
    await upsertDaily(env.DB, row({ date: "2025-01-01" }));
    await handleScheduled(DAILY_CRON, env, NOW);
    expect(await count()).toBe(0);
    expect(await env.DB.prepare("SELECT COUNT(*) AS n FROM snapshot").first("n")).toBe(0);
    await handleScheduled(PUBLISH_CRON, env, NOW);
    expect(await env.DB.prepare("SELECT COUNT(*) AS n FROM snapshot").first("n")).toBe(1);
  });
});

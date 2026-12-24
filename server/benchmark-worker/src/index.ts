/**
 * DigitsCore v1.1 "다른 사용자 평균" Worker.
 *
 *   POST /v1/daily              upsert one daily summary (schema 1) by pid + date
 *   POST /v1/delete             {"pids": [...]} delete every row of those IDs
 *   GET  /v1/benchmark_v1.json  averages table (rebuilt twice a day), ETag / If-None-Match
 *
 * Privacy: this code never reads `CF-Connecting-IP`, `X-Forwarded-For` or `request.cf`,
 * never logs, and stores no IP or receive time. Rate limits are keyed by participant ID
 * or by a fixed route key.
 */

import { pruneOldRows, publishBenchmark, TABLE_NAME } from "./aggregate";
import { todayEpochDay, validateDaily, validateDelete, type DailyRow } from "./validate";

export const PUBLISH_CRON = "0 0,12 * * *";
export const DAILY_CRON = "30 1 * * *";

/** A daily summary is ~1 KB; delete with 64 IDs is ~2.5 KB. */
export const MAX_DAILY_BYTES = 4 * 1024;
export const MAX_DELETE_BYTES = 4 * 1024;

export interface Limiter {
  limit(options: { key: string }): Promise<{ success: boolean }>;
}

export interface Env {
  DB: D1Database;
  /** Per participant ID (writes and deletes). Optional so local tools work without it. */
  PID_LIMITER?: Limiter;
  /** Per route, shared by every client at one Cloudflare location. */
  GLOBAL_LIMITER?: Limiter;
}

const JSON_HEADERS = { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" };

function json(status: number, body: unknown, extra: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...JSON_HEADERS, ...extra } });
}

const error = (status: number, code: string, extra?: Record<string, string>) => json(status, { error: code }, extra);

async function allowed(limiter: Limiter | undefined, key: string): Promise<boolean> {
  if (!limiter) return true;
  try {
    return (await limiter.limit({ key })).success;
  } catch {
    // Fail open: the rate limiter is a guard, not part of correctness.
    return true;
  }
}

class TooLarge extends Error {}

/** Reads at most [max] bytes; throws [TooLarge] beyond that, whatever Content-Length says. */
export async function readLimited(request: Request, max: number): Promise<string> {
  const declared = request.headers.get("Content-Length");
  if (declared !== null && Number(declared) > max) throw new TooLarge();
  if (!request.body) return "";
  const reader = request.body.getReader();
  const chunks: Uint8Array[] = [];
  let size = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.byteLength;
    if (size > max) {
      await reader.cancel();
      throw new TooLarge();
    }
    chunks.push(value);
  }
  const all = new Uint8Array(size);
  let offset = 0;
  for (const c of chunks) {
    all.set(c, offset);
    offset += c.byteLength;
  }
  return new TextDecoder("utf-8", { fatal: true, ignoreBOM: false }).decode(all);
}

async function readJson(request: Request, max: number): Promise<{ ok: true; value: unknown } | { ok: false; response: Response }> {
  const type = request.headers.get("Content-Type") ?? "";
  if (!/^application\/json\b/i.test(type)) return { ok: false, response: error(415, "content_type") };
  let text: string;
  try {
    text = await readLimited(request, max);
  } catch (e) {
    if (e instanceof TooLarge) return { ok: false, response: error(413, "too_large") };
    return { ok: false, response: error(400, "invalid:body") };
  }
  try {
    return { ok: true, value: JSON.parse(text) };
  } catch {
    return { ok: false, response: error(400, "invalid:json") };
  }
}

const UPSERT_COLUMNS = [
  "pid", "date", "day_type", "age_band", "gender", "lifestyle",
  "final", "avg", "min", "max",
  ...Array.from({ length: 24 }, (_, h) => `h${h}`),
  "managed_min", "screen_min", "unlocks", "unlock_effect", "longest_rest_min",
  "goal_set", "goals_met", "streak_bucket", "usage_period", "coverage_pct", "imported",
  "maker", "android", "model_version", "app_version",
  "app_opens", "app_min", "widget", "widget_taps",
];

const UPSERT_SQL =
  `INSERT INTO daily (${UPSERT_COLUMNS.join(", ")}) VALUES (${UPSERT_COLUMNS.map((_, i) => `?${i + 1}`).join(", ")}) ` +
  `ON CONFLICT(pid, date) DO UPDATE SET ` +
  UPSERT_COLUMNS.filter((c) => c !== "pid" && c !== "date").map((c) => `${c} = excluded.${c}`).join(", ");

function upsertValues(r: DailyRow): (string | number | null)[] {
  return [
    r.pid, r.date, r.dayType, r.ageBand, r.gender, r.lifestyle,
    r.final, r.avg, r.min, r.max,
    ...r.hourly,
    r.managedMin, r.screenMin, r.unlocks, r.unlockEffect, r.longestRestMin,
    r.goalSet ? 1 : 0, r.goalsMet, r.streakBucket, r.usagePeriod, r.coveragePct, r.imported ? 1 : 0,
    r.maker, r.android, r.modelVersion, r.appVersion,
    r.appOpens, r.appMin, r.widget === null ? null : r.widget ? 1 : 0, r.widgetTaps,
  ];
}

export async function upsertDaily(db: D1Database, row: DailyRow): Promise<void> {
  await db.prepare(UPSERT_SQL).bind(...upsertValues(row)).run();
}

export async function deletePids(db: D1Database, pids: string[]): Promise<number> {
  const placeholders = pids.map((_, i) => `?${i + 1}`).join(", ");
  const r = await db.prepare(`DELETE FROM daily WHERE pid IN (${placeholders})`).bind(...pids).run();
  return r.meta.changes ?? 0;
}

async function handleDaily(request: Request, env: Env, nowMs: number): Promise<Response> {
  if (!(await allowed(env.GLOBAL_LIMITER, "daily"))) return error(429, "rate_limited", { "Retry-After": "60" });
  const body = await readJson(request, MAX_DAILY_BYTES);
  if (!body.ok) return body.response;
  const result = validateDaily(body.value, nowMs);
  if (!result.ok) return error(400, result.error);
  if (!(await allowed(env.PID_LIMITER, `daily:${result.value.pid}`))) return error(429, "rate_limited", { "Retry-After": "60" });
  await upsertDaily(env.DB, result.value);
  return json(200, { ok: true });
}

async function handleDelete(request: Request, env: Env): Promise<Response> {
  if (!(await allowed(env.GLOBAL_LIMITER, "delete"))) return error(429, "rate_limited", { "Retry-After": "60" });
  const body = await readJson(request, MAX_DELETE_BYTES);
  if (!body.ok) return body.response;
  const result = validateDelete(body.value);
  if (!result.ok) return error(400, result.error);
  // Keyed by the first ID in sorted order: the app always sends the same set together.
  const key = `delete:${[...result.value].sort()[0]}`;
  if (!(await allowed(env.PID_LIMITER, key))) return error(429, "rate_limited", { "Retry-After": "60" });
  await deletePids(env.DB, result.value);
  return json(200, { ok: true });
}

/** True when an If-None-Match header matches [etag] (weak comparison, `*` allowed). */
export function etagMatches(header: string | null, etag: string): boolean {
  if (!header) return false;
  const strip = (t: string) => t.trim().replace(/^W\//, "");
  return header.split(",").some((t) => t.trim() === "*" || strip(t) === strip(etag));
}

async function handleTable(request: Request, env: Env): Promise<Response> {
  if (!(await allowed(env.GLOBAL_LIMITER, "table"))) return error(429, "rate_limited", { "Retry-After": "60" });
  const row = await env.DB.prepare("SELECT body, etag FROM snapshot WHERE name = ?1")
    .bind(TABLE_NAME)
    .first<{ body: string; etag: string }>();
  if (!row) return error(404, "not_ready");
  const headers = { "Content-Type": "application/json; charset=utf-8", ETag: row.etag, "Cache-Control": "public, max-age=3600" };
  if (etagMatches(request.headers.get("If-None-Match"), row.etag)) return new Response(null, { status: 304, headers });
  return new Response(request.method === "HEAD" ? null : row.body, { status: 200, headers });
}

export async function handleRequest(request: Request, env: Env, nowMs = Date.now()): Promise<Response> {
  const { pathname } = new URL(request.url);
  const route = (methods: string[], fn: () => Promise<Response>) =>
    methods.includes(request.method) ? fn() : Promise.resolve(error(405, "method", { Allow: methods.join(", ") }));
  try {
    switch (pathname) {
      case "/v1/daily":
        return await route(["POST"], () => handleDaily(request, env, nowMs));
      case "/v1/delete":
        return await route(["POST"], () => handleDelete(request, env));
      case "/v1/benchmark_v1.json":
        return await route(["GET", "HEAD"], () => handleTable(request, env));
      default:
        return error(404, "not_found");
    }
  } catch {
    // No details: errors could otherwise carry request data into responses.
    return error(500, "server");
  }
}

export async function handleScheduled(cron: string, env: Env, nowMs = Date.now()): Promise<void> {
  const today = todayEpochDay(nowMs);
  if (cron === PUBLISH_CRON) await publishBenchmark(env.DB, today);
  else if (cron === DAILY_CRON) await pruneOldRows(env.DB, today);
}

export default {
  fetch(request, env) {
    return handleRequest(request, env);
  },
  scheduled(controller, env, ctx) {
    ctx.waitUntil(handleScheduled(controller.cron, env, controller.scheduledTime));
  },
} satisfies ExportedHandler<Env>;

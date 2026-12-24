/**
 * Validation of `POST /v1/daily` (schema 1) and `POST /v1/delete`.
 * The wire format is fixed by the app; see docs/BENCHMARK.md.
 *
 * Only whitelisted fields are copied into [DailyRow]. Unknown fields are ignored
 * and never stored. Error codes name the field, never echo the value.
 */

export const SCHEMA = 1;
export const MAX_DELETE_PIDS = 64;

/** How far the reported local date may be from the server's UTC date. */
export const DATE_PAST_DAYS = 6;
export const DATE_FUTURE_DAYS = 1;

const UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const DATE = /^(\d{4})-(\d{2})-(\d{2})$/;
const APP_VERSION = /^[0-9A-Za-z.+-]{1,32}$/;

export const AGE_BANDS = ["14-19", "20s", "30s", "40s", "50+", "none"] as const;
export const GENDERS = ["male", "female", "none"] as const;
export const LIFESTYLES = ["worker", "student", "other", "none"] as const;
const DAY_TYPES = ["weekday", "weekend"] as const;
const STREAK_BUCKETS = ["0", "1-6", "7-13", "14-29", "30+"] as const;
const USAGE_PERIODS = ["<7", "7-30", "30+"] as const;
const MAKERS = ["samsung", "google", "xiaomi", "other"] as const;

export interface DailyRow {
  pid: string;
  date: string;
  dayType: "weekday" | "weekend";
  ageBand: string;
  gender: string;
  lifestyle: string;
  final: number;
  avg: number;
  min: number;
  max: number;
  hourly: (number | null)[];
  managedMin: number;
  screenMin: number;
  unlocks: number;
  unlockEffect: number;
  longestRestMin: number;
  goalSet: boolean;
  goalsMet: number;
  streakBucket: string;
  usagePeriod: string;
  coveragePct: number;
  imported: boolean;
  maker: string;
  android: number;
  modelVersion: number;
  appVersion: string;
  /** Use of DigitsCore itself; null when an older app did not send `appUse`. */
  appOpens: number | null;
  appMin: number | null;
  widget: boolean | null;
  widgetTaps: number | null;
}

export type Result<T> = { ok: true; value: T } | { ok: false; error: string };

class Invalid extends Error {}

function fail(field: string): never {
  throw new Invalid(field);
}

function obj(v: unknown, field: string): Record<string, unknown> {
  if (typeof v !== "object" || v === null || Array.isArray(v)) fail(field);
  return v as Record<string, unknown>;
}

function int(v: unknown, field: string, lo: number, hi: number): number {
  if (typeof v !== "number" || !Number.isInteger(v) || v < lo || v > hi) fail(field);
  return v;
}

function num(v: unknown, field: string, lo: number, hi: number): number {
  if (typeof v !== "number" || !Number.isFinite(v) || v < lo || v > hi) fail(field);
  return v;
}

function bool(v: unknown, field: string): boolean {
  if (typeof v !== "boolean") fail(field);
  return v;
}

function oneOf<T extends string>(v: unknown, field: string, allowed: readonly T[]): T {
  if (typeof v !== "string" || !(allowed as readonly string[]).includes(v)) fail(field);
  return v as T;
}

export function normalizePid(v: unknown): string | null {
  if (typeof v !== "string" || v.length !== 36) return null;
  const lower = v.toLowerCase();
  return UUID_V4.test(lower) ? lower : null;
}

/** Days since epoch for a valid YYYY-MM-DD, or null. */
export function epochDay(date: string): number | null {
  const m = DATE.exec(date);
  if (!m) return null;
  const y = Number(m[1]), mo = Number(m[2]), d = Number(m[3]);
  const ms = Date.UTC(y, mo - 1, d);
  const back = new Date(ms);
  if (back.getUTCFullYear() !== y || back.getUTCMonth() !== mo - 1 || back.getUTCDate() !== d) return null;
  return Math.floor(ms / 86_400_000);
}

export function dayString(epochDayValue: number): string {
  return new Date(epochDayValue * 86_400_000).toISOString().slice(0, 10);
}

export function todayEpochDay(nowMs: number): number {
  return Math.floor(nowMs / 86_400_000);
}

/** Server-side rounding to 10 minutes, matching the app, so precise minutes are never stored. */
function round10(v: number): number {
  return Math.round(v / 10) * 10;
}

export function validateDaily(input: unknown, nowMs: number): Result<DailyRow> {
  try {
    const root = obj(input, "body");
    if (root.schema !== SCHEMA) fail("schema");

    const pid = normalizePid(root.pid) ?? fail("pid");

    if (typeof root.date !== "string") fail("date");
    const day = epochDay(root.date) ?? fail("date");
    const today = todayEpochDay(nowMs);
    if (day < today - DATE_PAST_DAYS || day > today + DATE_FUTURE_DAYS) fail("date");

    int(root.tzOffsetMin, "tzOffsetMin", -720, 840);

    const dayType = oneOf(root.dayType, "dayType", DAY_TYPES);
    // 1970-01-01 was a Thursday: (day + 4) % 7 gives 0 = Sunday.
    const weekday = (((day + 4) % 7) + 7) % 7;
    const expected = weekday === 0 || weekday === 6 ? "weekend" : "weekday";
    if (dayType !== expected) fail("dayType");

    const profile = obj(root.profile, "profile");
    const ageBand = oneOf(profile.ageBand, "profile.ageBand", AGE_BANDS);
    const gender = oneOf(profile.gender, "profile.gender", GENDERS);
    const lifestyle = oneOf(profile.lifestyle, "profile.lifestyle", LIFESTYLES);

    const score = obj(root.score, "score");
    const final = int(score.final, "score.final", 1, 99);
    const avg = int(score.avg, "score.avg", 1, 99);
    const min = int(score.min, "score.min", 1, 99);
    const max = int(score.max, "score.max", 1, 99);
    if (min > max || final < min || final > max || avg < min || avg > max) fail("score");

    if (!Array.isArray(score.hourly) || score.hourly.length !== 24) fail("score.hourly");
    const hourly = score.hourly.map((h) => (h === null ? null : int(h, "score.hourly", 1, 99)));
    if (hourly.every((h) => h === null)) fail("score.hourly");

    const managedMin = round10(int(root.managedMin, "managedMin", 0, 1440));
    const screenMin = round10(int(root.screenMin, "screenMin", 0, 1440));
    const unlocks = int(root.unlocks, "unlocks", 0, 3000);
    const unlockEffect = Math.round(num(root.unlockEffect, "unlockEffect", -100, 100) * 10) / 10;
    const longestRestMin = round10(int(root.longestRestMin, "longestRestMin", 0, 10080));

    const goals = obj(root.goals, "goals");
    const goalSet = bool(goals.set, "goals.set");
    const goalsMet = int(goals.met, "goals.met", 0, 3);

    const streakBucket = oneOf(root.streakBucket, "streakBucket", STREAK_BUCKETS);
    const usagePeriod = oneOf(root.usagePeriod, "usagePeriod", USAGE_PERIODS);

    const quality = obj(root.quality, "quality");
    const coveragePct = int(quality.coveragePct, "quality.coveragePct", 0, 100);
    const imported = bool(quality.imported, "quality.imported");

    const device = obj(root.device, "device");
    const maker = oneOf(device.maker, "device.maker", MAKERS);
    const android = int(device.android, "device.android", 1, 99);
    const modelVersion = int(device.model, "device.model", 1, 999);
    if (typeof device.app !== "string" || !APP_VERSION.test(device.app)) fail("device.app");
    const appVersion = device.app;

    // Optional since 1.1.6. Older apps leave it out.
    let appOpens: number | null = null, appMin: number | null = null;
    let widget: boolean | null = null, widgetTaps: number | null = null;
    if (root.appUse !== undefined) {
      const use = obj(root.appUse, "appUse");
      appOpens = int(use.opens, "appUse.opens", 0, 1000);
      appMin = int(use.min, "appUse.min", 0, 1440);
      widget = bool(use.widget, "appUse.widget");
      widgetTaps = int(use.widgetTaps, "appUse.widgetTaps", 0, 1000);
    }

    return {
      ok: true,
      value: {
        pid, date: root.date, dayType, ageBand, gender, lifestyle,
        final, avg, min, max, hourly,
        managedMin, screenMin, unlocks, unlockEffect, longestRestMin,
        goalSet, goalsMet, streakBucket, usagePeriod, coveragePct, imported,
        maker, android, modelVersion, appVersion,
        appOpens, appMin, widget, widgetTaps,
      },
    };
  } catch (e) {
    if (e instanceof Invalid) return { ok: false, error: `invalid:${e.message}` };
    throw e;
  }
}

export function validateDelete(input: unknown): Result<string[]> {
  if (typeof input !== "object" || input === null || Array.isArray(input)) return { ok: false, error: "invalid:body" };
  const pids = (input as Record<string, unknown>).pids;
  if (!Array.isArray(pids) || pids.length === 0 || pids.length > MAX_DELETE_PIDS) return { ok: false, error: "invalid:pids" };
  const out = new Set<string>();
  for (const p of pids) {
    const n = normalizePid(p);
    if (!n) return { ok: false, error: "invalid:pids" };
    out.add(n);
  }
  return { ok: true, value: [...out] };
}

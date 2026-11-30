import { validateDaily, type DailyRow } from "../src/validate";

/** Monday 2026-12-07 00:00 UTC: the weekly cron run used in tests. */
export const NOW = Date.UTC(2026, 11, 7, 0, 0, 0);

export function pid(i: number): string {
  return `00000000-0000-4000-8000-${i.toString(16).padStart(12, "0")}`;
}

function dayTypeOf(date: string): "weekday" | "weekend" {
  const d = new Date(`${date}T00:00:00Z`).getUTCDay();
  return d === 0 || d === 6 ? "weekend" : "weekday";
}

/** The example of docs/BENCHMARK.md, completed to 24 hourly slots. */
export function summary(overrides: Record<string, unknown> = {}): Record<string, any> {
  const date = (overrides.date as string) ?? "2026-12-06";
  return {
    schema: 1,
    pid: pid(1),
    date,
    tzOffsetMin: 540,
    dayType: dayTypeOf(date),
    profile: { ageBand: "30s", gender: "none", lifestyle: "worker" },
    score: { final: 72, avg: 70, min: 58, max: 81, hourly: Array.from({ length: 24 }, (_, h) => (h < 7 ? null : 70)) },
    managedMin: 80,
    screenMin: 250,
    unlocks: 63,
    unlockEffect: -2.1,
    longestRestMin: 120,
    goals: { set: true, met: 2 },
    streakBucket: "7-13",
    usagePeriod: "30+",
    quality: { coveragePct: 96, imported: false },
    device: { maker: "samsung", android: 15, model: 6, app: "1.1.0" },
    ...overrides,
  };
}

/** A validated row for direct inserts; validation is done "on" its own date. */
export function row(overrides: Record<string, unknown> = {}): DailyRow {
  const s = summary(overrides);
  const r = validateDaily(s, Date.parse(`${s.date}T12:00:00Z`));
  if (!r.ok) throw new Error(r.error);
  return r.value;
}
